// LANGUAGE: +JvmRecordSupport +AnnotationAllUseSiteTarget
// ENABLE_JVM_PREVIEW

// FILE: JavaFieldComponent.java
package annos;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.RECORD_COMPONENT, ElementType.FIELD})
public @interface JavaFieldComponent {
}

// FILE: JavaMethodComponent.java
package annos;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.RECORD_COMPONENT, ElementType.METHOD})
public @interface JavaMethodComponent {
}

// FILE: JavaParamComponent.java
package annos;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.RECORD_COMPONENT, ElementType.PARAMETER})
public @interface JavaParamComponent {
}

// FILE: main.kt
import annos.JavaFieldComponent
import annos.JavaMethodComponent
import annos.JavaParamComponent

@JvmRecord
data class Person(
    @all:JavaFieldComponent
    @all:JavaMethodComponent
    @all:JavaParamComponent
    val name: String
)
