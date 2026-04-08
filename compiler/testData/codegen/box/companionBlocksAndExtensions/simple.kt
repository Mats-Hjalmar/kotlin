// LANGUAGE: +CompanionBlocksAndExtensions
// IGNORE_BACKEND_K1: ANY
// WITH_SDLIB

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
    return A.compBlockVal + A.compBlockFun("a") + A.compExtVal + A.compExtFun("b") + J.compExtValJ + J.compExtFunJ("c")
}
