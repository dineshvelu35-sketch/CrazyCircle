package com.crazycircle.truthordare.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Hand-drawn line icons on a 24-unit grid (round caps, 1.8 stroke). Tinted by Icon(). */
object Ic {
    private val cache = HashMap<String, ImageVector>()

    private fun line(name: String, vararg paths: String, filled: List<String> = emptyList()): ImageVector =
        cache.getOrPut(name) {
            val b = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
            paths.forEach { d ->
                b.addPath(
                    pathData = addPathNodes(d),
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = 1.8f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
            filled.forEach { d -> b.addPath(pathData = addPathNodes(d), fill = SolidColor(Color.Black)) }
            b.build()
        }

    val home get() = line("home", "M4 10.5 L12 4 L20 10.5", "M6 9.2 V19.5 H18 V9.2", "M10 19.5 V14.5 H14 V19.5")
    val play get() = line("play", "M7 8 H17 C19.8 8 21 10.5 21 13.5 C21 16.5 19.8 18 18.5 18 C17 18 16.2 15.5 15 15.5 H9 C7.8 15.5 7 18 5.5 18 C4.2 18 3 16.5 3 13.5 C3 10.5 4.2 8 7 8 Z", "M7.5 10.8 V13.6", "M6.1 12.2 H8.9", filled = listOf("M15.4 11.2 a0.9 0.9 0 1 0 0.01 0 Z", "M17.6 13.1 a0.9 0.9 0 1 0 0.01 0 Z"))
    val trophy get() = line("trophy", "M8 4 H16 V10 C16 12.5 14.2 14 12 14 C9.8 14 8 12.5 8 10 Z", "M8 6 H5 C5 9 6.3 10.2 8.2 10.4", "M16 6 H19 C19 9 17.7 10.2 15.8 10.4", "M12 14 V17", "M8.5 20 H15.5", "M9.5 17 H14.5 V20")
    val gear get() = line("gear", "M12 9 a3 3 0 1 0 0.01 0 Z", "M12 3 V5 M12 19 V21 M3 12 H5 M19 12 H21 M5.6 5.6 L7 7 M17 17 L18.4 18.4 M5.6 18.4 L7 17 M17 7 L18.4 5.6", "M12 6.5 a5.5 5.5 0 1 0 0.01 0 Z")
    val sun get() = line("sun", "M12 8 a4 4 0 1 0 0.01 0 Z", "M12 2.5 V4.5 M12 19.5 V21.5 M2.5 12 H4.5 M19.5 12 H21.5 M5.3 5.3 L6.7 6.7 M17.3 17.3 L18.7 18.7 M5.3 18.7 L6.7 17.3 M17.3 6.7 L18.7 5.3")
    val moon get() = line("moon", "M19.5 14.5 C18.4 15 17.2 15.3 16 15.3 C11.5 15.3 8.4 12 8.4 7.6 C8.4 6.2 8.7 5 9.3 4 C5.9 5 3.5 8.2 3.5 11.9 C3.5 16.6 7.4 20.5 12.1 20.5 C15.5 20.5 18.4 18.4 19.5 14.5 Z")
    val gift get() = line("gift", "M4 9 H20 V12.5 H4 Z", "M5.5 12.5 V20 H18.5 V12.5", "M12 9 V20", "M12 9 C10.5 9 7.5 8.5 7.5 6.5 C7.5 5 9.5 4.5 10.6 5.8 C11.4 6.7 12 9 12 9 C12 9 12.6 6.7 13.4 5.8 C14.5 4.5 16.5 5 16.5 6.5 C16.5 8.5 13.5 9 12 9")
    val bubble get() = line("bubble", "M5 5 H19 C20.1 5 21 5.9 21 7 V14 C21 15.1 20.1 16 19 16 H11 L7 19.5 V16 H5 C3.9 16 3 15.1 3 14 V7 C3 5.9 3.9 5 5 5 Z", "M8 10.5 H8.01 M12 10.5 H12.01 M16 10.5 H16.01")
    val bolt get() = line("bolt", "M13.5 2.5 L5.5 13.5 H11.5 L10.5 21.5 L18.5 10.5 H12.5 Z")
    val timer get() = line("timer", "M12 7.5 a6.5 6.5 0 1 0 0.01 0 Z", "M12 10.5 V14 L14.2 15.4", "M10 3 H14", "M18 6.5 L19.4 5.1")
    val heart get() = line("heart", "M12 20 C12 20 3.5 15 3.5 9 C3.5 6.5 5.4 4.5 7.8 4.5 C9.6 4.5 11.1 5.6 12 7.2 C12.9 5.6 14.4 4.5 16.2 4.5 C18.6 4.5 20.5 6.5 20.5 9 C20.5 15 12 20 12 20 Z")
    val heartFull get() = line("heartFull", filled = listOf("M12 20 C12 20 3.5 15 3.5 9 C3.5 6.5 5.4 4.5 7.8 4.5 C9.6 4.5 11.1 5.6 12 7.2 C12.9 5.6 14.4 4.5 16.2 4.5 C18.6 4.5 20.5 6.5 20.5 9 C20.5 15 12 20 12 20 Z"))
    val share get() = line("share", "M12 15 V3.5", "M7.5 8 L12 3.5 L16.5 8", "M5 12 V19 C5 19.6 5.4 20 6 20 H18 C18.6 20 19 19.6 19 19 V12")
    val send get() = line("send", "M21 3 L10 14", "M21 3 L14.5 21 L10 14 L3 9.5 Z")
    val image get() = line("image", "M4 5 H20 V19 H4 Z", "M4 16 L9 11 L13 15 L15.5 12.5 L20 17", "M15.5 8.5 a1.3 1.3 0 1 0 0.01 0 Z")
    val playTri get() = line("playTri", "M8 5.5 V18.5 L18.5 12 Z")
    val back get() = line("back", "M15 5 L8 12 L15 19")
    val close get() = line("close", "M6 6 L18 18 M18 6 L6 18")
    val check get() = line("check", "M5 12.5 L10 17.5 L19 7")
    val skip get() = line("skip", "M5 6 L12 12 L5 18 Z", "M12 6 L19 12 L12 18 Z")
    val wheel get() = line("wheel", "M12 3 a9 9 0 1 0 0.01 0 Z", "M12 3 V21 M3 12 H21 M5.6 5.6 L18.4 18.4 M18.4 5.6 L5.6 18.4", "M12 10 a2 2 0 1 0 0.01 0 Z")
    val bottle get() = line("bottle", "M10 2.5 H14 V6 C14 7 17 8.5 17 11.5 V20 C17 20.8 16.3 21.5 15.5 21.5 H8.5 C7.7 21.5 7 20.8 7 20 V11.5 C7 8.5 10 7 10 6 Z", "M7 13 H17")
    val box get() = line("box", "M3.5 8 L12 4 L20.5 8 L12 12 Z", "M3.5 8 V16.5 L12 20.5 V12", "M20.5 8 V16.5 L12 20.5", "M7.8 6 L16.2 10")
    val cards get() = line("cards", "M8 4 H18 C18.6 4 19 4.4 19 5 V17 C19 17.6 18.6 18 18 18 H8 C7.4 18 7 17.6 7 17 V5 C7 4.4 7.4 4 8 4 Z", "M7 7 L4.6 7.8 C4 8 3.8 8.5 4 9.1 L7 19.2", "M13 8.5 L14.2 10.6 L16.4 11 L14.8 12.5 L15.2 14.8 L13 13.7 L10.8 14.8 L11.2 12.5 L9.6 11 L11.8 10.6 Z")
    val shuffle get() = line("shuffle", "M3 7 H7 C9.5 7 11 9 12 12 C13 15 14.5 17 17 17 H21", "M3 17 H7 C8.6 17 9.8 16.2 10.6 15", "M13.4 9 C14.2 7.8 15.4 7 17 7 H21", "M18.5 4.5 L21 7 L18.5 9.5", "M18.5 14.5 L21 17 L18.5 19.5")
    val puzzle get() = line("puzzle", "M5 7 H9 C9 5.3 10 4.3 11.3 4.3 C12.6 4.3 13.5 5.3 13.5 7 H17 V10.5 C18.7 10.5 19.7 11.4 19.7 12.7 C19.7 14 18.7 15 17 15 V19 H13.5 C13.5 17.3 12.6 16.3 11.3 16.3 C10 16.3 9 17.3 9 19 H5 Z")
    val flame get() = line("flame", "M12 21 C8.1 21 5.5 18.4 5.5 15 C5.5 11 9 9.5 9.5 5.5 C11.8 7 12.5 9 12.5 10.5 C13.5 9.8 14.2 8.8 14.4 7.5 C16.9 9.5 18.5 12.3 18.5 15 C18.5 18.4 15.9 21 12 21 Z", "M12 21 C10.6 21 9.6 20 9.6 18.6 C9.6 16.8 11.2 16 12 14.4 C12.8 16 14.4 16.8 14.4 18.6 C14.4 20 13.4 21 12 21 Z")
    val star get() = line("star", "M12 3.5 L14.6 8.9 L20.5 9.7 L16.2 13.8 L17.3 19.6 L12 16.8 L6.7 19.6 L7.8 13.8 L3.5 9.7 L9.4 8.9 Z")
    val clock get() = line("clock", "M12 3.5 a8.5 8.5 0 1 0 0.01 0 Z", "M12 7.5 V12 L15 14")
    val plus get() = line("plus", "M12 5 V19 M5 12 H19")
    val trash get() = line("trash", "M4.5 7 H19.5", "M9.5 7 V4.5 H14.5 V7", "M6.5 7 L7.5 20 H16.5 L17.5 7", "M10.3 10.5 V16.5 M13.7 10.5 V16.5")
    val users get() = line("users", "M9 11 a3.5 3.5 0 1 0 0.01 0 Z", "M2.5 20 C2.5 16.5 5.4 14.5 9 14.5 C12.6 14.5 15.5 16.5 15.5 20", "M16 4.6 C17.6 5 18.6 6.4 18.6 8 C18.6 9.6 17.6 11 16 11.4", "M18 14.8 C20.2 15.5 21.5 17.4 21.5 20")
    val globe get() = line("globe", "M12 3 a9 9 0 1 0 0.01 0 Z", "M3 12 H21", "M12 3 C14.5 5.5 15.6 8.6 15.6 12 C15.6 15.4 14.5 18.5 12 21 C9.5 18.5 8.4 15.4 8.4 12 C8.4 8.6 9.5 5.5 12 3 Z")
    val bell get() = line("bell", "M6 16.5 V11 C6 7.7 8.7 5 12 5 C15.3 5 18 7.7 18 11 V16.5 L19.5 18 H4.5 Z", "M10 20.5 C10.4 21.3 11.1 21.7 12 21.7 C12.9 21.7 13.6 21.3 14 20.5", "M12 3 V5")
    val speaker get() = line("speaker", "M4 9.5 H7.5 L12 5.5 V18.5 L7.5 14.5 H4 Z", "M15.5 9 C16.4 9.8 16.9 10.9 16.9 12 C16.9 13.1 16.4 14.2 15.5 15", "M18 6.5 C19.6 7.9 20.5 9.9 20.5 12 C20.5 14.1 19.6 16.1 18 17.5")
    val vibrate get() = line("vibrate", "M8.5 4 H15.5 V20 H8.5 Z", "M11 17 H13", "M5 8.5 V15.5 M19 8.5 V15.5 M2.5 10 V14 M21.5 10 V14")
    val userPlus get() = line("userPlus", "M10 11 a3.5 3.5 0 1 0 0.01 0 Z", "M3.5 20 C3.5 16.5 6.4 14.5 10 14.5 C11.4 14.5 12.7 14.8 13.8 15.4", "M18.5 13 V19 M15.5 16 H21.5")
    val grid get() = line("grid", "M4 4 H10 V10 H4 Z", "M14 4 H20 V10 H14 Z", "M4 14 H10 V20 H4 Z", "M14 14 H20 V20 H14 Z")
    val info get() = line("info", "M12 3.5 a8.5 8.5 0 1 0 0.01 0 Z", "M12 11 V16.5", "M12 7.8 V8")
    val lock get() = line("lock", "M6 11 H18 V20 H6 Z", "M8.5 11 V8 C8.5 6 10 4.5 12 4.5 C14 4.5 15.5 6 15.5 8 V11")
    val pencil get() = line("pencil", "M4 20 L5 15.5 L15.5 5 C16.3 4.2 17.7 4.2 18.5 5 L19 5.5 C19.8 6.3 19.8 7.7 19 8.5 L8.5 19 Z", "M14 6.5 L17.5 10")
    val chevron get() = line("chevron", "M9.5 6 L15.5 12 L9.5 18")
    val palette get() = line("palette", "M12 3.5 C7.3 3.5 3.5 7.3 3.5 12 C3.5 16.7 7.3 20.5 12 20.5 C13.1 20.5 13.6 19.8 13.6 19 C13.6 17.9 12.8 17.6 12.8 16.6 C12.8 15.7 13.5 15 14.4 15 H16.5 C18.7 15 20.5 13.2 20.5 11 C20.5 6.9 16.7 3.5 12 3.5 Z", filled = listOf("M8 11.2 a1.2 1.2 0 1 0 0.01 0 Z", "M11 7.6 a1.2 1.2 0 1 0 0.01 0 Z", "M15.3 8.4 a1.2 1.2 0 1 0 0.01 0 Z"))
    val reverse get() = line("reverse", "M4 9 H17 L13.5 5.5", "M20 15 H7 L10.5 18.5")
    val levelUp get() = line("levelUp", "M4 19 H8 V14 H12 V9 H16 V5 H20")

    // mode icons
    val laugh get() = line("laugh", "M12 3.5 a8.5 8.5 0 1 0 0.01 0 Z", "M8 9.5 L10 10.5 L8 11.5 M16 9.5 L14 10.5 L16 11.5", "M7.5 14 H16.5 C16.5 16.5 14.5 18 12 18 C9.5 18 7.5 16.5 7.5 14 Z")
    val balloon get() = line("balloon", "M12 3 C15.3 3 17.5 5.6 17.5 8.8 C17.5 12.5 14.8 15.5 12 15.5 C9.2 15.5 6.5 12.5 6.5 8.8 C6.5 5.6 8.7 3 12 3 Z", "M11 15.5 L12 17 L13 15.5", "M12 17 C11 18.5 13 19.5 12 21.5")
    val house get() = line("house", "M3.5 11 L12 4 L20.5 11", "M5.5 9.5 V20 H18.5 V9.5", "M12 17.5 C12 17.5 9 15.7 9 13.7 C9 12.7 9.8 12 10.6 12 C11.2 12 11.7 12.3 12 12.9 C12.3 12.3 12.8 12 13.4 12 C14.2 12 15 12.7 15 13.7 C15 15.7 12 17.5 12 17.5 Z")
    val headphones get() = line("headphones", "M4.5 15 V12.5 C4.5 8.4 7.9 5 12 5 C16.1 5 19.5 8.4 19.5 12.5 V15", "M4.5 14 H7.5 V20 H5.5 C4.9 20 4.5 19.6 4.5 19 Z", "M19.5 14 H16.5 V20 H18.5 C19.1 20 19.5 19.6 19.5 19 Z")
    val cap get() = line("cap", "M2.5 9.5 L12 5 L21.5 9.5 L12 14 Z", "M6.5 11.5 V16 C6.5 17.5 9 18.8 12 18.8 C15 18.8 17.5 17.5 17.5 16 V11.5", "M21.5 9.5 V14.5")
    val bunk get() = line("bunk", "M4 3.5 V20.5 M20 3.5 V20.5", "M4 10 H20 M4 17 H20", "M6 10 C6 8.6 7 7.8 8.2 7.8 C9.4 7.8 10.2 8.6 10.2 10", "M6 17 C6 15.6 7 14.8 8.2 14.8 C9.4 14.8 10.2 15.6 10.2 17")
    val friends get() = line("friends", "M8 9 a3 3 0 1 0 0.01 0 Z", "M16 9 a3 3 0 1 0 0.01 0 Z", "M2.5 19.5 C2.5 16.3 5 14.5 8 14.5 C9.8 14.5 11.1 15.1 12 16 C12.9 15.1 14.2 14.5 16 14.5 C19 14.5 21.5 16.3 21.5 19.5")
    val hearts get() = line("hearts", "M9 18 C9 18 3 14.3 3 10 C3 8.2 4.4 6.8 6.1 6.8 C7.4 6.8 8.4 7.6 9 8.7 C9.6 7.6 10.6 6.8 11.9 6.8 C13.6 6.8 15 8.2 15 10 C15 14.3 9 18 9 18 Z", "M15.5 13.5 C17.8 12 21 9.6 21 7 C21 5.6 19.9 4.5 18.6 4.5 C17.6 4.5 16.8 5.1 16.3 6")
    val party get() = line("party", "M4 20 L8.5 7 L17 15.5 Z", "M13 4 C13 5.5 14 6 15 6", "M18 9 C19 8 20.5 8.2 21 9", "M16 3.5 V4 M20.5 5 V5.5 M19 13 V13.5")
    val spiral get() = line("spiral", "M12 12 C12 11 13 10.5 13.7 11 C14.6 11.6 14.4 13.2 13.3 13.8 C11.7 14.6 9.9 13.4 9.8 11.6 C9.7 9.3 11.9 7.8 14 8.2 C16.8 8.8 18 12 16.9 14.6 C15.6 17.6 11.8 18.6 9 17.1 C5.8 15.4 5 11.2 6.8 8.2 C8.6 5.2 12.6 4.1 15.8 5.3")
    val briefcase get() = line("briefcase", "M3.5 8 H20.5 V19 H3.5 Z", "M9 8 V5.5 H15 V8", "M3.5 13 H20.5", "M11 12 H13 V14 H11 Z")
    val question get() = line("question", "M12 3.5 a8.5 8.5 0 1 0 0.01 0 Z", "M9.5 9.5 C9.5 8 10.6 7 12 7 C13.4 7 14.5 8 14.5 9.3 C14.5 11.2 12 11.4 12 13.5", "M12 16.8 V17")
    val rings get() = line("rings", "M9 12 a4.5 4.5 0 1 0 0.01 0 Z", "M15 12 a4.5 4.5 0 1 0 0.01 0 Z")
    val wink get() = line("wink", "M12 3.5 a8.5 8.5 0 1 0 0.01 0 Z", "M7.6 10 H10.2", "M15 9.3 V10.5", "M8 14.3 C9.6 16.6 14.4 16.6 16 14.3")
    val heartBolt get() = line("heartBolt", "M12 20 C12 20 3.5 15 3.5 9 C3.5 6.5 5.4 4.5 7.8 4.5 C9.6 4.5 11.1 5.6 12 7.2 C12.9 5.6 14.4 4.5 16.2 4.5 C18.6 4.5 20.5 6.5 20.5 9 C20.5 15 12 20 12 20 Z", "M12.8 8.8 L10.6 12.4 H13.4 L11.2 16")
    val suitcase get() = line("suitcase", "M5 8 H19 V19 H5 Z", "M9 8 V5 H15 V8", "M9 8 V19 M15 8 V19", "M7 19 V20.5 M17 19 V20.5")
}
