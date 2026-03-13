// Copyright 2010-2026 JetBrains s.r.o. and Kotlin Programming Language
// contributors. Use of this source code is governed by the Apache 2.0 license
// that can be found in the license/LICENSE.txt file.

#include "Intrinsics.h"

#include "KotlinIntrinsics.h"

#include "llvm/IR/Attributes.h"
#include "llvm/IR/Function.h"
#include "llvm/IR/Module.h"
#include <initializer_list>

using namespace llvm;

static Type *ptr(Module &M) { return PointerType::get(M.getContext(), 0); }

static Function *declareKotlinIntrinsic(Module &M, const Twine &N, Type *Result,
                                        std::initializer_list<Type *> Params) {
  auto *FunTy = FunctionType::get(Result, Params, /*isVarArg=*/false);
  auto *F = Function::Create(FunTy, Function::ExternalLinkage,
                          Twine("llvm.kotlin.") + N, M);
  F->addFnAttr(Attribute::NoUnwind);
  return F;
}

LLVMValueRef LLVMKotlinDeclareAllocIntrinsic(LLVMModuleRef M) {
  Module *Mod = unwrap(M);
  return wrap(declareKotlinIntrinsic(*Mod, Twine("alloc"), ptr(*Mod),
                                     {ptr(*Mod), ptr(*Mod)}));
}
