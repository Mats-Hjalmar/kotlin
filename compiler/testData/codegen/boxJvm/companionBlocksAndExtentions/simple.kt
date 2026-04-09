// TARGET_BACKEND: JVM
// CHECK_BYTECODE_LISTING
// LANGUAGE: +CompanionBlocksAndExtensions


// FILE: J.java

public class J {}

// FILE: k.kt

import J

class A {

    companion {
        val compBlockVal: String = "compBlockVal "
        fun compBlockFun(k: String = "") = "compBlockFun: $k "
    }

}
companion val A.compExtVal: String = "compExtVal "
companion fun A.compExtFun(k: String = "") = "compExtFun: $k "

companion val J.compExtValJ: String = "compExtValJ "
companion fun J.compExtFunJ(k: String = "") = "compExtFunJ: $k "


fun box(): String {
    return "OK"
}
