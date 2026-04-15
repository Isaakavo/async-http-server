import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.channels.Selector
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals

class ConcurrencyTest {

    @Test
    fun `supervisorScope isolates child failures - sibling completes normally`() = runBlocking {
        val completed = AtomicInteger(0)
        val errored = AtomicInteger(0)
        val handler = CoroutineExceptionHandler { _, _ -> errored.incrementAndGet() }

        withContext(handler) {
            supervisorScope {
                // Child 1 — completes normally after a short wait
                launch {
                    delay(50)
                    completed.incrementAndGet()
                }
                // Child 2 — fails immediately
                launch {
                    throw RuntimeException("intentional failure")
                }
            }
        }

        assertEquals(1, completed.get(), "Normal child must complete despite sibling failure")
        assertEquals(1, errored.get(), "Only the failing child must trigger the error handler")
    }

    @Test
    fun `multiple connections handled concurrently without interference`() = runBlocking {
        val selector = Selector.open()
        val selectorJob = launchTestSelectorLoop(selector)
        val completed = AtomicInteger(0)

        val request = "GET /test HTTP/1.1\r\nHost: localhost\r\n\r\n".toByteArray()

        supervisorScope {
            repeat(3) {
                val (client, server) = createConnectedPair()
                client.write(ByteBuffer.wrap(request))

                launch {
                    handleConnection(server, selector)
                    completed.incrementAndGet()
                    client.close()
                }
            }
        }

        selectorJob.cancel()
        selectorJob.join()
        selector.close()

        assertEquals(3, completed.get(), "All 3 connections must complete independently")
    }

    @Test
    fun `CoroutineExceptionHandler receives exception from failed connection`() = runBlocking {
        val selector = Selector.open()
        val selectorJob = launchTestSelectorLoop(selector)
        val caughtMessages = mutableListOf<String>()
        val handler = CoroutineExceptionHandler { _, e -> caughtMessages.add(e.message ?: "") }

        val (client, server) = createConnectedPair()
        // Write data so handler proceeds past awaitReadable, then throws
        client.write(ByteBuffer.wrap("GET /test HTTP/1.1\r\n\r\n".toByteArray()))

        withContext(handler) {
            supervisorScope {
                launch {
                    server.use {
                        // simulate a handler that reads and then fails
                        awaitReadable(server, selector)
                        throw RuntimeException("handler error")
                    }
                }
            }
        }

        selectorJob.cancel()
        selectorJob.join()
        client.close()
        selector.close()

        assertEquals(1, caughtMessages.size, "CEH must be invoked exactly once")
        assertEquals("handler error", caughtMessages[0])
    }
}

// Thin wrapper to expose awaitReadable for testing without going through handleConnection
private suspend fun awaitReadable(channel: java.nio.channels.SocketChannel, selector: Selector) =
    channel.awaitReadable(selector)
