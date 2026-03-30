/*
 * Copyright 2010-2026 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

@file:OptIn(ExperimentalAnnotationsInMetadata::class)

package org.jetbrains.kotlin.backend.konan.serialization

import kotlinx.metadata.klib.*
import org.jetbrains.kotlin.backend.common.serialization.CompatibilityMode
import org.jetbrains.kotlin.backend.common.serialization.IrModuleDeserializer
import org.jetbrains.kotlin.backend.common.serialization.IrModuleDeserializerKind
import org.jetbrains.kotlin.backend.common.serialization.encodings.BinarySymbolData
import org.jetbrains.kotlin.backend.common.serialization.signature.PublicIdSignatureComputer
import org.jetbrains.kotlin.descriptors.*
import org.jetbrains.kotlin.descriptors.impl.PackageFragmentDescriptorImpl
import org.jetbrains.kotlin.ir.AbstractIrFileEntry
import org.jetbrains.kotlin.ir.UNDEFINED_OFFSET
import org.jetbrains.kotlin.ir.declarations.*
import org.jetbrains.kotlin.ir.declarations.impl.IrConstructorImpl
import org.jetbrains.kotlin.ir.declarations.impl.IrFactoryImpl
import org.jetbrains.kotlin.ir.declarations.impl.IrFileImpl
import org.jetbrains.kotlin.ir.declarations.impl.IrFunctionImpl
import org.jetbrains.kotlin.ir.declarations.impl.IrModuleFragmentImpl
import org.jetbrains.kotlin.ir.declarations.impl.IrPropertyImpl
import org.jetbrains.kotlin.ir.expressions.IrAnnotation
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.expressions.impl.IrAnnotationImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrAnnotationImplRaw
import org.jetbrains.kotlin.ir.expressions.impl.IrClassReferenceImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrConstImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrGetEnumValueImpl
import org.jetbrains.kotlin.ir.symbols.*
import org.jetbrains.kotlin.ir.symbols.impl.IrClassSymbolImpl
import org.jetbrains.kotlin.ir.symbols.impl.IrConstructorSymbolImpl
import org.jetbrains.kotlin.ir.symbols.impl.IrFileSymbolImpl
import org.jetbrains.kotlin.ir.symbols.impl.IrPropertySymbolImpl
import org.jetbrains.kotlin.ir.symbols.impl.IrSimpleFunctionSymbolImpl
import org.jetbrains.kotlin.ir.symbols.impl.IrValueParameterSymbolImpl
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.IrTypeArgument
import org.jetbrains.kotlin.ir.types.SimpleTypeNullability
import org.jetbrains.kotlin.ir.types.impl.IrSimpleTypeImpl
import org.jetbrains.kotlin.ir.types.impl.IrStarProjectionImpl
import org.jetbrains.kotlin.ir.types.impl.makeTypeProjection
import org.jetbrains.kotlin.ir.types.starProjectedType
import org.jetbrains.kotlin.ir.util.*
import org.jetbrains.kotlin.library.KotlinAbiVersion
import org.jetbrains.kotlin.library.KotlinLibrary
import org.jetbrains.kotlin.library.components.metadata
import org.jetbrains.kotlin.library.metadata.isCInteropLibrary
import org.jetbrains.kotlin.library.metadataVersion
import org.jetbrains.kotlin.name.*
import org.jetbrains.kotlin.types.Variance
import org.jetbrains.kotlin.utils.addIfNotNull
import kotlin.metadata.*
import kotlin.metadata.ClassKind as KmClassKind
import kotlin.metadata.Modality as KmModality
import kotlin.metadata.Visibility as KmVisibility
import org.jetbrains.kotlin.ir.types.defaultType
import org.jetbrains.kotlin.resolve.scopes.MemberScope
import org.jetbrains.kotlin.utils.addToStdlib.assignFrom

internal class KonanInteropModuleDeserializerK2(
        moduleDescriptor: ModuleDescriptor,
        override val klib: KotlinLibrary,
        override val moduleDependencies: Collection<IrModuleDeserializer>,
        private val linker: KonanIrLinker,
        private val cenumsProvider: IrProviderForCEnumAndCStructStubsK2,
) : IrModuleDeserializer(moduleDescriptor, klib.versions.abiVersion ?: KotlinAbiVersion.CURRENT) {
    init {
        require(klib.isCInteropLibrary())
    }

    private val symbolTable = linker.symbolTable
    private val builtIns = linker.builtIns
    private val signatureComputer = PublicIdSignatureComputer(KonanManglerIr, markAllAsCInterop = true)
    private val deserializedCallableDeclarations = mutableListOf<IrDeclaration>()
    private val deserializedClasses = mutableListOf<IrClass>()
    private val referencedCallableSymbolsBySignature = mutableMapOf<IdSignature, IrSymbol>()
    private val irFileByFqName = mutableMapOf<String, IrFile>()
    private val annotatedElementsToDeserializeLater = mutableMapOf<IrMutableAnnotationContainer, List<KmAnnotation>>()

    // When the metadata element(s) at a given key get deserialized to IR, their value in the maps below is replaced with null to save memory.
    private val metadataClassesByName: MutableMap<ClassId, KmClass?>
    private val metadataTypeAliasesByName: MutableMap<ClassId, KmTypeAlias?>
    private val metadataFunctionsByName: MutableMap<CallableId, MutableList<KmFunction>?>
    private val metadataPropertiesByName: MutableMap<CallableId, MutableList<KmProperty>?>

    init {
        val moduleMetadata = KlibModuleMetadata.readStrict(
                object : KlibModuleMetadata.MetadataLibraryProvider {
                    private val metadataComponent = klib.metadata
                    override val moduleHeaderData get() = metadataComponent.moduleHeaderData
                    override val metadataVersion = KlibMetadataVersion((klib.metadataVersion?.toArray()
                            ?: error("No metadata version specified in ${klib.location}")))

                    override fun packageMetadataParts(fqName: String) = metadataComponent.getPackageFragmentNames(fqName)
                    override fun packageMetadata(fqName: String, partName: String) = metadataComponent.getPackageFragment(fqName, partName)
                }
        )

        val classes = mutableMapOf<ClassId, KmClass?>()
        val typeAliases = mutableMapOf<ClassId, KmTypeAlias?>()
        val functions = mutableMapOf<CallableId, MutableList<KmFunction>?>()
        val properties = mutableMapOf<CallableId, MutableList<KmProperty>?>()
        for (packageFragment in moduleMetadata.fragments) {
            for (clazz in packageFragment.classes) {
                val pkgFqName = clazz.name.substringBeforeLast('/').replace("/", ".")
                val classFqName = clazz.name.substringAfterLast('/')
                val classId = ClassId(FqName(pkgFqName), FqName(classFqName), false)
                classes[classId] = clazz
            }

            val pkg = packageFragment.pkg ?: continue
            val packageFqName = packageFragment.fqName?.let(::FqName) ?: continue
            for (typeAlias in pkg.typeAliases) {
                val id = ClassId(packageFqName, FqName(typeAlias.name), false)
                typeAliases[id] = typeAlias
            }
            for (function in pkg.functions) {
                val id = CallableId(packageFqName, Name.identifier(function.name))
                functions.computeIfAbsent(id) { mutableListOf() }?.add(function)
            }
            for (property in pkg.properties) {
                val id = CallableId(packageFqName, Name.identifier(property.name))
                properties.computeIfAbsent(id) { mutableListOf() }?.add(property)
            }
        }

        metadataClassesByName = classes
        metadataTypeAliasesByName = typeAliases
        metadataFunctionsByName = functions
        metadataPropertiesByName = properties
    }

    override val moduleFragment: IrModuleFragment = IrModuleFragmentImpl(moduleDescriptor)
    override val kind get() = IrModuleDeserializerKind.DESERIALIZED

    private fun IdSignature.isInteropSignature() = IdSignature.Flags.IS_NATIVE_INTEROP_LIBRARY.test()

    private fun IdSignature.CommonSignature.asTopLevelCallableId(): CallableId? {
        if (nameSegments.size > 1) return null
        return CallableId(FqName(packageFqName), Name.identifier(shortName))
    }


    override fun contains(idSig: IdSignature): Boolean {
        if (!idSig.isInteropSignature() || !idSig.isPubliclyVisible || !idSig.hasTopLevel) {
            return false
        }

        val topLevelSig = ((idSig as? IdSignature.AccessorSignature)?.propertySignature ?: idSig)
                .topLevelSignature() as? IdSignature.CommonSignature ?: return false

        val classId = ClassId(FqName(topLevelSig.packageFqName), FqName(topLevelSig.declarationFqName), false)
        if (classId in metadataClassesByName || classId in metadataTypeAliasesByName) return true

        val callableId = topLevelSig.asTopLevelCallableId() ?: return false
        if (callableId in metadataFunctionsByName || callableId in metadataPropertiesByName) return true

        return false
    }

    override fun tryDeserializeIrSymbol(idSig: IdSignature, symbolKind: BinarySymbolData.SymbolKind): IrSymbol? {
        val symbol = symbolTable.referenceSymbolByKind(idSig, symbolKind) ?: return null
        if (symbol.isBound) return symbol

        var searchForSymbolKind = symbolKind
        var commonSig = idSig
        if (commonSig is IdSignature.AccessorSignature) {
            commonSig = commonSig.propertySignature
            searchForSymbolKind = BinarySymbolData.SymbolKind.PROPERTY_SYMBOL
        }
        commonSig = commonSig as? IdSignature.CommonSignature ?: return null

        if (symbolKind == BinarySymbolData.SymbolKind.FUNCTION_SYMBOL ||
                symbolKind == BinarySymbolData.SymbolKind.PROPERTY_SYMBOL ||
                symbolKind == BinarySymbolData.SymbolKind.CONSTRUCTOR_SYMBOL) {
            referencedCallableSymbolsBySignature[idSig] = symbol
        }

        if (commonSig.nameSegments.size > 1) {
            val topLevelClassSig = commonSig.topLevelSignature()
            tryDeserializeIrSymbol(topLevelClassSig, BinarySymbolData.SymbolKind.CLASS_SYMBOL)
        } else {
            when (searchForSymbolKind) {
                BinarySymbolData.SymbolKind.CLASS_SYMBOL -> {
                    val classId = ClassId(FqName(commonSig.packageFqName), FqName(commonSig.declarationFqName), false)
                    val metadataClass = metadataClassesByName.replace(classId, null) ?: return null
                    val irFile = getOrCreateIrFile(metadataClass.file, classId.packageFqName)

                    val irClass = deserializeClass(metadataClass, irFile)
                    irFile.addChild(irClass)
                }
                BinarySymbolData.SymbolKind.TYPEALIAS_SYMBOL -> {}
                BinarySymbolData.SymbolKind.FUNCTION_SYMBOL -> {
                    val callableId = commonSig.asTopLevelCallableId() ?: return null
                    metadataFunctionsByName.replace(callableId, null)?.let { metadataFunctions ->
                        for (kmFunction in metadataFunctions) {
                            val irFile = getOrCreateIrFile(kmFunction.file, callableId.packageName)
                            val function = deserializeFunction(kmFunction, irFile)
                            irFile.addChild(function)
                        }
                    }
                }
                BinarySymbolData.SymbolKind.PROPERTY_SYMBOL -> {
                    val callableId = commonSig.asTopLevelCallableId() ?: return null
                    metadataPropertiesByName.replace(callableId, null)?.let { metadataProperties ->
                        for (kmProperty in metadataProperties) {
                            val irFile = getOrCreateIrFile(kmProperty.file, callableId.packageName)
                            val property = deserializeProperty(kmProperty, irFile)
                            irFile.addChild(property)
                        }
                    }
                }
                BinarySymbolData.SymbolKind.ENUM_ENTRY_SYMBOL -> {}
                else -> return null
            }
        }

        return symbol
    }

    private fun SymbolTable.referenceSymbolByKind(idSig: IdSignature, symbolKind: BinarySymbolData.SymbolKind): IrSymbol? {
        return when (symbolKind) {
            BinarySymbolData.SymbolKind.CLASS_SYMBOL -> referenceClass(idSig)
            BinarySymbolData.SymbolKind.TYPEALIAS_SYMBOL -> referenceTypeAlias(idSig)
            BinarySymbolData.SymbolKind.CONSTRUCTOR_SYMBOL -> referenceConstructor(idSig)
            BinarySymbolData.SymbolKind.FUNCTION_SYMBOL -> referenceSimpleFunction(idSig)
            BinarySymbolData.SymbolKind.PROPERTY_SYMBOL -> referenceProperty(idSig)
            BinarySymbolData.SymbolKind.ENUM_ENTRY_SYMBOL -> referenceEnumEntry(idSig)
            BinarySymbolData.SymbolKind.FIELD_SYMBOL -> referenceField(idSig)
            else -> null
        }
    }

    private fun findClassifierSymbol(classifier: KmClassifier, mayBeCinterop: Boolean): IrSymbol {
        if (classifier is KmClassifier.TypeParameter) TODO("Type parameter reference")

        val classifierName = when (classifier) {
            is KmClassifier.Class -> classifier.name
            is KmClassifier.TypeAlias -> classifier.name
        }
        val signatureKind = when (classifier) {
            is KmClassifier.Class -> BinarySymbolData.SymbolKind.CLASS_SYMBOL
            is KmClassifier.TypeAlias -> BinarySymbolData.SymbolKind.TYPEALIAS_SYMBOL
        }
        return findClassifierSymbol(classifierName, signatureKind, mayBeCinterop)
    }

    private fun findClassifierSymbol(classifierName: ClassName, signatureKind: BinarySymbolData.SymbolKind, mayBeCinterop: Boolean): IrSymbol {
        require(!classifierName.isLocalClassName()) { "Local/anonymous classes are not supported: $classifierName" }
        val pkgFqName = classifierName.substringBeforeLast('/').replace("/", ".")
        val classFqName = classifierName.substringAfterLast('/')

        if (mayBeCinterop) {
            // At this point we don't know if the referenced class comes from CInterop or not. So we try both.
            // TODO: or Flags.IS_EXPECTS
            // paref: We could check the classes in current module first.
            val cinteropFlag = IdSignature.Flags.IS_NATIVE_INTEROP_LIBRARY.encode(true)
            val cinteropSignature = IdSignature.CommonSignature(pkgFqName, classFqName, null, cinteropFlag, null)
            linker.tryDeserializeSymbol(cinteropSignature, signatureKind, this@KonanInteropModuleDeserializerK2).first?.let {
                return it
            }
        }

        val regularSignature = IdSignature.CommonSignature(pkgFqName, classFqName, null, 0, null)
        return linker.deserializeOrReturnUnboundIrSymbolIfPartialLinkageEnabled(regularSignature, signatureKind, this@KonanInteropModuleDeserializerK2)
    }

    override fun deserializedSymbolNotFound(idSig: IdSignature): Nothing = error("No C-Interop symbol found for $idSig")

    private fun scheduleAnnotations(element: IrMutableAnnotationContainer, annotations: List<KmAnnotation>) {
        if (annotations.isNotEmpty()) {
            annotatedElementsToDeserializeLater[element] = annotations
        }
    }

    override fun postProcess() {
        super.postProcess()
        for ((element, annotations) in annotatedElementsToDeserializeLater) {
            element.annotations = annotations.map { deserializeAnnotation(it) }
        }

        for (declaration in deserializedCallableDeclarations) {
            val signature = signatureComputer.computeSignature(declaration)
            val referencedSymbol = referencedCallableSymbolsBySignature[signature]
            when (declaration) {
                is IrSimpleFunction -> {
                    val newSymbol = referencedSymbol as IrSimpleFunctionSymbol? ?: IrSimpleFunctionSymbolImpl(signature = signature)
                    newSymbol.bind(declaration)
                    (declaration as IrFunctionImpl).symbol = newSymbol
                    symbolTable.declareSimpleFunction(signature, { newSymbol }, { declaration })
                }
                is IrConstructor -> {
                    val newSymbol = referencedSymbol as IrConstructorSymbol? ?: IrConstructorSymbolImpl(signature = signature)
                    newSymbol.bind(declaration)
                    (declaration as IrConstructorImpl).symbol = newSymbol
                    symbolTable.declareConstructor(signature, { newSymbol }, { declaration })
                }
                is IrProperty -> {
                    val newSymbol = referencedSymbol as IrPropertySymbol? ?: IrPropertySymbolImpl(signature = signature)
                    newSymbol.bind(declaration)
                    (declaration as IrPropertyImpl).symbol = newSymbol
                    symbolTable.declareProperty(signature, { newSymbol }, { declaration })
                }
            }
        }

        deserializedCallableDeclarations.clear()
        referencedCallableSymbolsBySignature.clear()

        for (clazz in deserializedClasses) {
            if (cenumsProvider.generateAdditionalIrForClass(clazz)) {
                val parent = clazz.parent
                if (parent is IrFile) {
                    parent.declarations.add(clazz)
                }
            }
        }
    }


    private fun getOrCreateIrFile(klibSourceFile: KlibSourceFile?, packageFqName: FqName): IrFile {
        // TODO: Should it be IrExternalPackageFragment for most things?
        val fileFqName = packageFqName.asString() + klibSourceFile?.name?.let { ".$it" }
        return irFileByFqName.computeIfAbsent(fileFqName) {
            val fileName = klibSourceFile?.name ?: packageFqName.shortName().asString()
            val fileEntry = CInteropIrFileEntry(fileName)
            val descriptor = CInteropDeserializedPackageDescriptorK2(moduleDescriptor, packageFqName)
            val irFile = IrFileImpl(fileEntry, IrFileSymbolImpl(descriptor), packageFqName, moduleFragment)
            //moduleFragment.files += irFile
            irFile
        }
    }

    private fun deserializeClass(kmClass: KmClass, parent: IrDeclarationParent): IrClass {
        require(!kmClass.name.isLocalClassName()) { "Local/anonymous classes are not supported: $this" }
        val packageFqName = kmClass.name.substringBeforeLast('/').replace("/", ".")
        val classFqName = kmClass.name.substringAfterLast('/')
        val classSimpleName = classFqName.substringAfterLast('.')
        val signatureMask = IdSignature.Flags.IS_NATIVE_INTEROP_LIBRARY.encode(true)
        val signature = IdSignature.CommonSignature(packageFqName, classFqName, null, signatureMask, null)

        val clazz = symbolTable.declareClass(signature, { IrClassSymbolImpl(signature = signature) }) { symbol ->
            IrFactoryImpl.createClass(
                    startOffset = UNDEFINED_OFFSET,
                    endOffset = UNDEFINED_OFFSET,
                    symbol = symbol,
                    origin = IrDeclarationOrigin.IR_EXTERNAL_DECLARATION_STUB,
                    name = Name.identifier(classSimpleName),
                    visibility = kmClass.visibility.toDescriptorVisibility(),
                    modality = kmClass.modality.toDescriptorModality(),
                    kind = kmClass.kind.toDescriptorClassKind(),
                    isCompanion = kmClass.kind == KmClassKind.COMPANION_OBJECT,
                    isInner = kmClass.isInner,
                    isExpect = kmClass.isExpect,
                    isExternal = kmClass.isExternal,
                    isValue = kmClass.isValue,
                    isData = kmClass.isData,
                    isFun = kmClass.isFunInterface,
                    hasEnumEntries = kmClass.hasEnumEntries,
            )
        }

        require(kmClass.typeParameters.isEmpty()) { TODO("Class type parameters") }
        require(kmClass.inlineClassUnderlyingPropertyName == null) { TODO("inlineClassUnderlyingPropertyName") }
        require(kmClass.inlineClassUnderlyingType == null) { TODO("inlineClassUnderlyingType") }

        check(!(kmClass.isExternal && (parent as? IrClass)?.isExternal == false)) { "Inconsistent isExternal status of classes, need to account for that when creating" }

        scheduleAnnotations(clazz, kmClass.annotations)
        clazz.superTypes = kmClass.supertypes.map { it.toIrType() }
        clazz.createThisReceiverParameter()
        clazz.parent = parent

        for (kmConstructor in kmClass.constructors) {
            val functions = deserializeConstructor(kmConstructor, clazz)
            clazz.declarations += functions
        }
        for (kmProperty in kmClass.properties) {
            val functions = deserializeProperty(kmProperty, clazz)
            clazz.declarations += functions
        }
        for (kmFunction in kmClass.functions) {
            val functions = deserializeFunction(kmFunction, clazz)
            clazz.declarations += functions
        }
        for (nestedClassName in kmClass.nestedClasses) {
            val nestedClassId = ClassId(FqName(packageFqName), FqName(classFqName).child(Name.identifier(nestedClassName)), false)
            val nestedKmClass = metadataClassesByName.replace(nestedClassId, null) ?: continue
            val nestedClass = deserializeClass(nestedKmClass, clazz)
            clazz.declarations += nestedClass
        }

        linker.fakeOverrideBuilder.enqueueClass(clazz, signature, CompatibilityMode.CURRENT)
        deserializedClasses += clazz
        return clazz
    }

    private fun deserializeFunction(kmFunction: KmFunction, parent: IrDeclarationParent): IrSimpleFunction {
        val function = IrFactoryImpl.createSimpleFunction(
                startOffset = UNDEFINED_OFFSET,
                endOffset = UNDEFINED_OFFSET,
                origin = IrDeclarationOrigin.IR_EXTERNAL_DECLARATION_STUB,
                name = Name.identifier(kmFunction.name),
                symbol = IrSimpleFunctionSymbolImpl(),
                visibility = kmFunction.visibility.toDescriptorVisibility(),
                modality = kmFunction.modality.toDescriptorModality(),
                returnType = kmFunction.returnType.toIrType(),
                isExpect = kmFunction.isExpect,
                isInfix = kmFunction.isInfix,
                isExternal = kmFunction.isExternal,
                isInline = kmFunction.isInline,
                isTailrec = kmFunction.isTailrec,
                isSuspend = kmFunction.isSuspend,
                isOperator = kmFunction.isOperator,
                containerSource = null,
        )
        function.parameters = buildList {
            if (parent is IrClass) {
                addIfNotNull(parent.thisReceiver?.copyTo(function))
            }
            kmFunction.receiverParameterType?.let {
                add(generateExtensionReceiverParameter(it.toIrType(), IrParameterKind.ExtensionReceiver,
                        kmFunction.extensionReceiverParameterAnnotations, function))
            }
            kmFunction.valueParameters.mapTo(this) { deserializeRegularParameter(it, function) }

            @OptIn(ExperimentalContextParameters::class)
            require(kmFunction.contextParameters.isEmpty()) { "Context parameters are not expected" }
        }
        function.parameters.forEach { it.parent = function }

        scheduleAnnotations(function, kmFunction.annotations)
        require(kmFunction.typeParameters.isEmpty()) { TODO("Function type parameters") }

        function.parent = parent
        deserializedCallableDeclarations += function
        return function
    }

    private fun deserializeConstructor(kmConstructor: KmConstructor, parent: IrClass): IrConstructor {
        val constructor = IrFactoryImpl.createConstructor(
                startOffset = UNDEFINED_OFFSET,
                endOffset = UNDEFINED_OFFSET,
                origin = IrDeclarationOrigin.IR_EXTERNAL_DECLARATION_STUB,
                name = SpecialNames.INIT,
                symbol = IrConstructorSymbolImpl(),
                visibility = kmConstructor.visibility.toDescriptorVisibility(),
                returnType = parent.defaultType,
                isExpect = false,
                isExternal = false,
                isInline = false,
                isPrimary = !kmConstructor.isSecondary,
                containerSource = null,
        )
        constructor.parameters = kmConstructor.valueParameters.map { deserializeRegularParameter(it, constructor) }
        constructor.parameters.forEach { it.parent = constructor }

        scheduleAnnotations(constructor, kmConstructor.annotations)

        constructor.parent = parent
        deserializedCallableDeclarations += constructor
        return constructor
    }

    private fun deserializeProperty(kmProperty: KmProperty, parent: IrDeclarationParent): IrProperty {
        val property = IrFactoryImpl.createProperty(
                startOffset = UNDEFINED_OFFSET,
                endOffset = UNDEFINED_OFFSET,
                origin = IrDeclarationOrigin.IR_EXTERNAL_DECLARATION_STUB,
                name = Name.identifier(kmProperty.name),
                symbol = IrPropertySymbolImpl(),
                visibility = kmProperty.visibility.toDescriptorVisibility(),
                modality = kmProperty.modality.toDescriptorModality(),
                isExpect = kmProperty.isExpect,
                isExternal = kmProperty.isExternal,
                isVar = kmProperty.isVar,
                isConst = kmProperty.isConst,
                isLateinit = kmProperty.isLateinit,
                isDelegated = kmProperty.isDelegated,
                containerSource = null,
        )
        property.getter = deserializeAccessor(kmProperty.getter, false, property, kmProperty, parent)
        property.getter?.parent = parent
        property.setter = kmProperty.setter?.let { deserializeAccessor(it, true, property, kmProperty, parent) }
        property.setter?.parent = parent

        scheduleAnnotations(property, kmProperty.annotations)
        require(kmProperty.typeParameters.isEmpty()) { TODO("Function type parameters") }

        property.parent = parent
        deserializedCallableDeclarations += property
        return property
    }

    private fun deserializeAccessor(kmAccessor: KmPropertyAccessorAttributes, isSetter: Boolean, irProperty: IrProperty, kmProperty: KmProperty, parent: IrDeclarationParent): IrSimpleFunction {
        val propertyType = kmProperty.returnType.toIrType()
        val accessor = IrFactoryImpl.createSimpleFunction(
                startOffset = UNDEFINED_OFFSET,
                endOffset = UNDEFINED_OFFSET,
                origin = IrDeclarationOrigin.IR_EXTERNAL_DECLARATION_STUB,
                name = if (isSetter) Name.special("<set-${irProperty.name}>") else Name.special("<get-${irProperty.name}>"),
                symbol = IrSimpleFunctionSymbolImpl(),
                visibility = kmAccessor.visibility.toDescriptorVisibility(),
                modality = kmAccessor.modality.toDescriptorModality(),
                returnType = if (isSetter) builtIns.unitType else propertyType,
                isExpect = kmProperty.isExpect,
                isInfix = false,
                isExternal = kmAccessor.isExternal,
                isInline = kmAccessor.isInline,
                isTailrec = false,
                isSuspend = false,
                isOperator = false,
                containerSource = null,
        )
        accessor.correspondingPropertySymbol = irProperty.symbol
        accessor.parameters = buildList {
            if (parent is IrClass) {
                addIfNotNull(parent.thisReceiver?.copyTo(accessor))
            }
            kmProperty.receiverParameterType?.let {
                add(generateExtensionReceiverParameter(it.toIrType(), IrParameterKind.ExtensionReceiver,
                        kmProperty.extensionReceiverParameterAnnotations, accessor))
            }
            if (isSetter) {
                add(
                        IrFactoryImpl.createValueParameter(
                                startOffset = UNDEFINED_OFFSET,
                                endOffset = UNDEFINED_OFFSET,
                                origin = IrDeclarationOrigin.IR_EXTERNAL_DECLARATION_STUB,
                                symbol = IrValueParameterSymbolImpl(),
                                name = Name.identifier("value"),
                                kind = IrParameterKind.Regular,
                                type = propertyType,
                                varargElementType = null,
                                isAssignable = false,
                                isCrossinline = false,
                                isNoinline = false,
                                isHidden = false,
                        )
                )
            }
        }
        accessor.parameters.forEach { it.parent = accessor }

        scheduleAnnotations(accessor, kmAccessor.annotations)
        require(kmProperty.typeParameters.isEmpty()) { TODO("Function type parameters") }

        accessor.parent = parent
        deserializedCallableDeclarations += accessor
        return accessor
    }

    private fun deserializeRegularParameter(kmParameter: KmValueParameter, parent: IrFunction): IrValueParameter {
        val parameter = IrFactoryImpl.createValueParameter(
                startOffset = UNDEFINED_OFFSET,
                endOffset = UNDEFINED_OFFSET,
                origin = IrDeclarationOrigin.IR_EXTERNAL_DECLARATION_STUB,
                symbol = IrValueParameterSymbolImpl(),
                name = Name.identifier(kmParameter.name),
                kind = IrParameterKind.Regular,
                type = kmParameter.type.toIrType(),
                varargElementType = kmParameter.varargElementType?.toIrType(),
                isAssignable = false,
                isCrossinline = kmParameter.isCrossinline,
                isNoinline = kmParameter.isNoinline,
                isHidden = false,
        )
        if (kmParameter.declaresDefaultValue) {
            parameter.defaultValue = parameter.createStubDefaultValue()
        }
        scheduleAnnotations(parameter, kmParameter.annotations)

        parameter.parent = parent
        return parameter
    }

    private fun generateExtensionReceiverParameter(type: IrType, kind: IrParameterKind, kmAnnotations: List<KmAnnotation>, parent: IrFunction): IrValueParameter {
        val parameter = IrFactoryImpl.createValueParameter(
                startOffset = UNDEFINED_OFFSET,
                endOffset = UNDEFINED_OFFSET,
                origin = IrDeclarationOrigin.IR_EXTERNAL_DECLARATION_STUB,
                name = SpecialNames.RECEIVER,
                kind = kind,
                type = type,
                symbol = IrValueParameterSymbolImpl(),
                isAssignable = false,
                varargElementType = null,
                isCrossinline = false,
                isNoinline = false,
                isHidden = false,
        )
        scheduleAnnotations(parameter, kmAnnotations)

        parameter.parent = parent
        return parameter
    }

    private fun KmVisibility.toDescriptorVisibility(): DescriptorVisibility = when (this) {
        KmVisibility.PUBLIC -> DescriptorVisibilities.PUBLIC
        KmVisibility.INTERNAL -> DescriptorVisibilities.INTERNAL
        KmVisibility.PROTECTED -> DescriptorVisibilities.PROTECTED
        KmVisibility.PRIVATE -> DescriptorVisibilities.PRIVATE
        KmVisibility.PRIVATE_TO_THIS -> DescriptorVisibilities.PRIVATE_TO_THIS
        KmVisibility.LOCAL -> DescriptorVisibilities.LOCAL
    }

    private fun KmModality.toDescriptorModality(): Modality = when (this) {
        KmModality.FINAL -> Modality.FINAL
        KmModality.OPEN -> Modality.OPEN
        KmModality.ABSTRACT -> Modality.ABSTRACT
        KmModality.SEALED -> Modality.SEALED
    }

    private fun KmClassKind.toDescriptorClassKind(): ClassKind = when (this) {
        KmClassKind.CLASS -> ClassKind.CLASS
        KmClassKind.INTERFACE -> ClassKind.INTERFACE
        KmClassKind.ANNOTATION_CLASS -> ClassKind.ANNOTATION_CLASS
        KmClassKind.ENUM_CLASS -> ClassKind.ENUM_CLASS
        KmClassKind.ENUM_ENTRY -> ClassKind.ENUM_ENTRY
        KmClassKind.OBJECT -> ClassKind.OBJECT
        KmClassKind.COMPANION_OBJECT -> ClassKind.OBJECT
    }


    private fun deserializeAnnotation(kmAnnotation: KmAnnotation): IrAnnotation {
        val annotationClassSymbol = findClassifierSymbol(kmAnnotation.className, BinarySymbolData.SymbolKind.CLASS_SYMBOL, mayBeCinterop = false) as IrClassSymbol
        val annotationClass = linker.getDeclaration(annotationClassSymbol) as? IrClass
        val constructor = annotationClass?.constructors?.firstOrNull { ctor ->
            ctor.parameters.map { it.name.asString() }.toSet().containsAll(kmAnnotation.arguments.keys)
        }
        if (constructor == null) {
            return IrAnnotationImplRaw(
                    UNDEFINED_OFFSET,
                    UNDEFINED_OFFSET,
                    type = linker.builtIns.anyType,
                    // An approximate signature of the missing annotation's constructor, so that PL prints something useful
                    // in case either a suitable constructor or the annotation class itself is not found.
                    symbol = IrConstructorSymbolImpl(signature = annotationClassSymbol.signature),
                    constructorTypeArgumentsCount = 0,
                    origin = null,
                    source = SourceElement.NO_SOURCE,
            )
        }

        val irAnnotation = IrAnnotationImpl(
                UNDEFINED_OFFSET,
                UNDEFINED_OFFSET,
                type = annotationClass.defaultType,
                symbol = constructor.symbol,
                typeArgumentsCount = constructor.allTypeParameters.size,
                constructorTypeArgumentsCount = constructor.typeParameters.size,
        )
        val irArguments = List(constructor.parameters.size) { index ->
            val name = constructor.parameters[index].name.asString()
            deserializeAnnotationArgument(kmAnnotation.arguments[name])
        }
        irAnnotation.arguments.assignFrom(irArguments)
        return irAnnotation
    }

    private fun deserializeAnnotationArgument(kmArgument: KmAnnotationArgument?): IrExpression? {
        return when (kmArgument) {
            null -> null
            is KmAnnotationArgument.AnnotationValue -> deserializeAnnotation(kmArgument.annotation)
            is KmAnnotationArgument.ArrayKClassValue -> TODO("ArrayKClassValue")
            is KmAnnotationArgument.ArrayValue -> {
                //TODO("ArrayValue")
                IrConstImpl.constNull(UNDEFINED_OFFSET, UNDEFINED_OFFSET, builtIns.anyNType)
            }
            is KmAnnotationArgument.EnumValue -> {
                val pkgFqName = kmArgument.enumClassName.substringBeforeLast('/').replace("/", ".")
                val enumEntryFqName = kmArgument.enumClassName.substringAfterLast('/') + "." + kmArgument.enumEntryName
                val regularSignature = IdSignature.CommonSignature(pkgFqName, enumEntryFqName, null, 0, null)
                val enumEntrySymbol = linker.deserializeOrReturnUnboundIrSymbolIfPartialLinkageEnabled(regularSignature,
                        BinarySymbolData.SymbolKind.ENUM_ENTRY_SYMBOL, this) as IrEnumEntrySymbol

                val classSymbol = findClassifierSymbol(kmArgument.enumClassName, BinarySymbolData.SymbolKind.CLASS_SYMBOL, mayBeCinterop = false) as IrClassSymbol
                val irType = classSymbol.defaultType

                IrGetEnumValueImpl(UNDEFINED_OFFSET, UNDEFINED_OFFSET, irType, enumEntrySymbol)
            }
            is KmAnnotationArgument.KClassValue -> {
                val classSymbol = findClassifierSymbol(kmArgument.className, BinarySymbolData.SymbolKind.CLASS_SYMBOL, mayBeCinterop = true) as IrClassSymbol
                IrClassReferenceImpl(UNDEFINED_OFFSET, UNDEFINED_OFFSET, builtIns.kClassClass.starProjectedType, classSymbol, classSymbol.defaultType)
            }
            is KmAnnotationArgument.BooleanValue -> IrConstImpl.boolean(UNDEFINED_OFFSET, UNDEFINED_OFFSET, builtIns.booleanType, kmArgument.value)
            is KmAnnotationArgument.ByteValue -> IrConstImpl.byte(UNDEFINED_OFFSET, UNDEFINED_OFFSET, builtIns.byteType, kmArgument.value)
            is KmAnnotationArgument.CharValue -> IrConstImpl.char(UNDEFINED_OFFSET, UNDEFINED_OFFSET, builtIns.charType, kmArgument.value)
            is KmAnnotationArgument.DoubleValue -> IrConstImpl.double(UNDEFINED_OFFSET, UNDEFINED_OFFSET, builtIns.doubleType, kmArgument.value)
            is KmAnnotationArgument.FloatValue -> IrConstImpl.float(UNDEFINED_OFFSET, UNDEFINED_OFFSET, builtIns.floatType, kmArgument.value)
            is KmAnnotationArgument.IntValue -> IrConstImpl.int(UNDEFINED_OFFSET, UNDEFINED_OFFSET, builtIns.intType, kmArgument.value)
            is KmAnnotationArgument.LongValue -> IrConstImpl.long(UNDEFINED_OFFSET, UNDEFINED_OFFSET, builtIns.longType, kmArgument.value)
            is KmAnnotationArgument.ShortValue -> IrConstImpl.short(UNDEFINED_OFFSET, UNDEFINED_OFFSET, builtIns.shortType, kmArgument.value)
            is KmAnnotationArgument.StringValue -> IrConstImpl.string(UNDEFINED_OFFSET, UNDEFINED_OFFSET, builtIns.stringType, kmArgument.value)
            is KmAnnotationArgument.UByteValue -> TODO("Ubyte")
            is KmAnnotationArgument.UIntValue -> TODO("Uint")
            is KmAnnotationArgument.ULongValue -> TODO("ULong")
            is KmAnnotationArgument.UShortValue -> TODO("Ushort")
        }
    }


    private fun KmType.toIrType(): IrType {
        require(flexibleTypeUpperBound == null) { "Flexible types are not supported in K/Native" }
        val classifier = findClassifierSymbol(classifier, mayBeCinterop = true)
        if (classifier is IrTypeAliasSymbol) {
            TODO("Well, there is type alias")
        }

        require(this.outerType == null) { TODO("outerType") }
        //require(this.abbreviatedType == null) { TODO("abbreviatedType") }
        require(this.annotations.isEmpty()) { TODO("type annotations") }

        classifier as IrClassifierSymbol
        return IrSimpleTypeImpl(
                classifier = classifier,
                nullability = if (isNullable) SimpleTypeNullability.MARKED_NULLABLE else SimpleTypeNullability.DEFINITELY_NOT_NULL,
                arguments = this.arguments.map { it.toIr() },
                annotations = emptyList(),
        )
    }

    private fun KmTypeProjection.toIr(): IrTypeArgument = when (this) {
        KmTypeProjection.STAR -> IrStarProjectionImpl
        else -> makeTypeProjection(type!!.toIrType(), variance!!.toIr())
    }

    private fun KmVariance.toIr(): Variance = when (this) {
        KmVariance.INVARIANT -> Variance.INVARIANT
        KmVariance.IN -> Variance.INVARIANT
        KmVariance.OUT -> Variance.OUT_VARIANCE
    }
}

private class CInteropIrFileEntry(
        override val name: String
) : AbstractIrFileEntry() {
    override val maxOffset: Int get() = error("C Interop file does not contain offsets")
    override val lineStartOffsets: IntArray get() = error("C Interop file does not contain offsets")
    override val firstRelevantLineIndex: Int get() = error("C Interop file does not contain offsets")
}

class CInteropDeserializedPackageDescriptorK2(module: ModuleDescriptor, fqName: FqName) : PackageFragmentDescriptorImpl(module, fqName) {
    override fun getMemberScope(): MemberScope = error("No K1 for you")
}