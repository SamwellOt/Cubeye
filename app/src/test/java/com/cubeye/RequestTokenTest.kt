package com.cubeye

import com.cubeye.ui.RequestToken
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RequestTokenTest {
    @Test
    fun invalidatedRequestIsStale() {
        val token = RequestToken()
        val first = token.next()
        assertTrue(token.isCurrent(first))
        token.invalidate()
        assertFalse(token.isCurrent(first))
    }

    @Test
    fun newerRequestSupersedesOlderOne() {
        val token = RequestToken()
        val first = token.next()
        val second = token.next()
        assertFalse(token.isCurrent(first))
        assertTrue(token.isCurrent(second))
    }
}
