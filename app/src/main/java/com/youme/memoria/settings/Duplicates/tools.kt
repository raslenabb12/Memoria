package com.youme.memoria.settings.Duplicates

import java.util.Random

class Lsh(dim: Int = 512, private val bits: Int = 10, private val tables: Int = 8, seed: Long = 42) {
    val tableCount = tables
    private val planes = Random(seed).let { r ->
        Array(tables) { Array(bits) { FloatArray(dim) { r.nextGaussian().toFloat() } } }
    }
    fun keys(v: FloatArray): IntArray = IntArray(tables) { t ->
        var k = 0
        for (b in 0 until bits) if (dot(planes[t][b], v) >= 0f) k = k or (1 shl b)
        k
    }
    fun dot(a: FloatArray, b: FloatArray): Float {
        var s = 0f
        for (i in a.indices) s += a[i] * b[i]
        return s
    }
}