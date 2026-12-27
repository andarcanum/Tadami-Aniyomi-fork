package eu.kanade.tachiyomi.network

import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verify
import okhttp3.Call
import okhttp3.Response
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import rx.Subscriber

class OkHttpExtensionsObservableTest {

    private class RequestingSubscriber : Subscriber<Response>() {
        val values = mutableListOf<Response>()
        var error: Throwable? = null
        var completed = false

        override fun onStart() {
            request(Long.MAX_VALUE)
        }

        override fun onNext(value: Response) {
            values += value
        }

        override fun onError(e: Throwable) {
            error = e
        }

        override fun onCompleted() {
            completed = true
        }
    }

    @Test
    fun `already unsubscribed subscriber cancels clone without executing`() {
        val call = mockk<Call>()
        val clone = mockk<Call>(relaxed = true)
        every { call.clone() } returns clone
        justRun { clone.cancel() }
        val subscriber = RequestingSubscriber()
        subscriber.unsubscribe()

        call.asObservable().subscribe(subscriber)

        verify(exactly = 1) { clone.cancel() }
        verify(exactly = 0) { clone.execute() }
    }

    @Test
    fun `delivers response to subscriber without closing it`() {
        val call = mockk<Call>()
        val clone = mockk<Call>(relaxed = true)
        val response = mockk<Response>(relaxed = true)
        every { call.clone() } returns clone
        every { clone.execute() } returns response
        val subscriber = RequestingSubscriber()

        call.asObservable().subscribe(subscriber)

        verify(exactly = 1) { clone.execute() }
        assertEquals(listOf(response), subscriber.values)
        assertTrue(subscriber.completed)
        assertNull(subscriber.error)
        verify(exactly = 0) { response.close() }
    }

    @Test
    fun `closes response when subscriber unsubscribes while request is in flight`() {
        val call = mockk<Call>()
        val clone = mockk<Call>(relaxed = true)
        val response = mockk<Response>(relaxed = true)
        every { call.clone() } returns clone
        justRun { clone.cancel() }
        val subscriber = RequestingSubscriber()
        every { clone.execute() } answers {
            subscriber.unsubscribe()
            response
        }

        call.asObservable().subscribe(subscriber)

        assertTrue(subscriber.values.isEmpty())
        assertNull(subscriber.error)
        verify(exactly = 1) { response.close() }
    }
}
