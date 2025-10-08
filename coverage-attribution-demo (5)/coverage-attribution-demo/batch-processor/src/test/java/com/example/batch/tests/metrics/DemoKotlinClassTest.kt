package com.example.batch.tests.metrics

import com.example.business.DemoKotlinClass
import com.example.business.control.client.demoClass
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class DemoKotlinClassTest {

    private val demo = DemoKotlinClass()
    private val demo1 = demoClass()
    @Test
    fun testAdd() {
        val result = demo.add(5, 3)
        assertEquals(8, result)
    }



    @Test
    fun testMultiply() {
        val result = demo.multiply(4, 6)
        assertEquals(24, result)
    }

    @Test
    fun testIsEven_trueCase() {
        assertTrue(demo.isEven(10))
    }

    @Test
    fun testIsEven_falseCase() {
        assertFalse(demo.isEven(7))
    }

    @Test
    fun `test Is Even_or_not , trr `()
    {

    }
}
