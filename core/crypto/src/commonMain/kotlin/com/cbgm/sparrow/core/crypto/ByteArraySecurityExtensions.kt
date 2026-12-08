package com.cbgm.sparrow.core.crypto

fun ByteArray.constantTimeEquals(other: ByteArray): Boolean {
    if (size != other.size) return false
    var difference = 0
    indices.forEach { index ->
        difference = difference or (this[index].toInt() xor other[index].toInt())
    }
    return difference == 0
}
