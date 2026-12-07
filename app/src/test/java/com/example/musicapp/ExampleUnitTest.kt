package com.example.musicapp

import app.cash.turbine.test
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ExampleUnitTest {

    interface Greeter {
        fun greet(): String
    }

    @Test
    fun turbineCollectsFlow() = runTest {
        flowOf("hola").test {
            assertEquals("hola", awaitItem())
            awaitComplete()
        }
    }

    @Test
    fun mockkCreatesStub() {
        val greeter = mockk<Greeter>()
        every { greeter.greet() } returns "hola"
        assertEquals("hola", greeter.greet())
    }
}
