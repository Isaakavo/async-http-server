import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.net.InetSocketAddress
import java.nio.ByteBuffer
import java.nio.channels.SelectionKey
import java.nio.channels.Selector
import java.nio.channels.ServerSocketChannel
import java.nio.channels.SocketChannel
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume

fun log(tag: String) = println("[${System.currentTimeMillis()}] $tag | thread: ${Thread.currentThread().name}")

suspend fun main() {
    try {
        coroutineScope {
            val selector = Selector.open()
            val serverSocketChannel = ServerSocketChannel.open()

            serverSocketChannel.configureBlocking(false)
            serverSocketChannel.socket().bind(InetSocketAddress(8080))
            serverSocketChannel.register(selector, SelectionKey.OP_ACCEPT)

            launch(Dispatchers.IO) {
                runSelectorLoop(selector, this)
            }
            awaitCancellation()
        }
    } catch (e: Exception) {
        println("[ERROR] ${e.message}")
    }
}

fun runSelectorLoop(
    selector: Selector,
    scope: CoroutineScope,
) {
    while (scope.isActive) {
        selector.select(100)
        val iterator = selector.selectedKeys().iterator()
        while (iterator.hasNext()) {
            val key = iterator.next()
            iterator.remove()

            when {
                key.isAcceptable -> {
                    log("[ACCEPT]")
                    val client = (key.channel() as ServerSocketChannel).accept()
                    client?.let {
                        it.configureBlocking(false)
                        scope.launch {
                            log("[LAUNCH]")
                            client.use { client ->
                                handleConnection(client, selector)
                            }
                        }
                    }
                }

                key.isReadable -> {
                    log("[READABLE]")
                    val continuation = key.attachment() as? Continuation<Unit>
                    key.interestOps(0)
                    key.attach(null)
                    continuation?.resume(Unit)
                }
            }
        }
    }
}

suspend fun SocketChannel.awaitReadable(selector: Selector) =
    suspendCancellableCoroutine<Unit> { continuation ->
        selector.wakeup()
        log("[AWAIT]")
        val key = this.register(selector, SelectionKey.OP_READ)
        key.attach(continuation)

        continuation.invokeOnCancellation {
            key.cancel()
            this.close()
        }
    }

suspend fun handleConnection(
    client: SocketChannel,
    selector: Selector,
) {
    log("[HANDLE]")
    val buffer = ByteBuffer.allocate(4096)

    client.awaitReadable(selector)

    val read = client.read(buffer)
    if (read > 0) {
        buffer.flip()
        val firstLine =
            Charsets.UTF_8
                .decode(buffer)
                .toString()
                .lines()
                .firstOrNull() ?: "unknown"
        if (firstLine.contains("failing")) {
            throw RuntimeException("intentional test failure")
        }
        if (firstLine.contains("normal")) {
            delay(3000) // keep this coroutine suspended while /failing comes in
        }
        log("[READ] request: $firstLine")
        buffer.clear()
        val response = "HTTP/1.1 200 OK\r\nContent-Length: 0\r\n\r\n"
        client.write(ByteBuffer.wrap(response.toByteArray()))
    } else {
        println("read was -1")
    }
    client.close()
    log("[CLOSE]")
}
