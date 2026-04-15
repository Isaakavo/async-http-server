import kotlinx.coroutines.isActive
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import java.nio.ByteBuffer
import java.nio.channels.Selector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class HandleConnectionTest {

    // --- Happy path ---

    @Test
    fun `returns 200 OK for valid HTTP GET request`() = runBlocking {
        val selector = Selector.open()
        val (client, server) = createConnectedPair()
        val selectorJob = launchTestSelectorLoop(selector)

        // Write data BEFORE launching the handler so OP_READ fires immediately on registration
        val request = "GET /test HTTP/1.1\r\nHost: localhost\r\n\r\n"
        client.write(ByteBuffer.wrap(request.toByteArray()))

        launch { handleConnection(server, selector) }.join()

        // Read response before closing selector
        client.configureBlocking(true)
        val buffer = ByteBuffer.allocate(1024)
        client.read(buffer)
        buffer.flip()
        val response = Charsets.UTF_8.decode(buffer).toString()

        selectorJob.cancel()
        selectorJob.join() // wait for IO thread to exit before closing selector
        client.close()
        selector.close()

        assertEquals("HTTP/1.1 200 OK\r\nContent-Length: 0\r\n\r\n", response)
    }

    // --- EOF path ---

    @Test
    fun `completes without exception when client disconnects before sending data`() = runBlocking {
        val selector = Selector.open()
        val (client, server) = createConnectedPair()
        val selectorJob = launchTestSelectorLoop(selector)

        // Close client immediately — server reads -1 (EOF)
        client.close()

        // Should complete without throwing
        launch { handleConnection(server, selector) }.join()

        selectorJob.cancel()
        selectorJob.join()
        selector.close()
    }

    // --- Cancellation path ---

    @Test
    fun `cancellation closes the server channel via invokeOnCancellation`() = runBlocking {
        val selector = Selector.open()
        val (client, server) = createConnectedPair()
        val selectorJob = launchTestSelectorLoop(selector)

        // Do NOT write anything — handler suspends at awaitReadable indefinitely
        val handlerJob = launch { handleConnection(server, selector) }

        yield() // let handler reach awaitReadable and suspend

        handlerJob.cancel()
        handlerJob.join()

        // invokeOnCancellation should have closed the server-side channel
        assertFalse(server.isOpen, "Channel must be closed by invokeOnCancellation")

        selectorJob.cancel()
        selectorJob.join()
        client.close()
        selector.close()
    }
}
