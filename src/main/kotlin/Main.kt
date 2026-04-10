import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.nio.ByteBuffer
import java.nio.channels.SelectionKey
import java.nio.channels.Selector
import java.nio.channels.ServerSocketChannel
import java.nio.channels.SocketChannel

suspend fun main() {
    val selector = Selector.open()
    val serverSocketChannel = ServerSocketChannel.open()
    val serverSocket = serverSocketChannel.socket()
    val buffer = ByteBuffer.allocate(256)

    serverSocketChannel.configureBlocking(false)
    serverSocket.bind(InetSocketAddress(8080))
    serverSocketChannel.register(selector, SelectionKey.OP_ACCEPT)

    while (true) {
        selector.select()
        println("[SELECT] thread ${Thread.currentThread().name}")
        val keys = selector.selectedKeys()
        val iterator = keys.iterator()
        while (iterator.hasNext()) {
            val key = iterator.next()
            when {
                key.isAcceptable -> {
                    withContext(Dispatchers.IO) {
                        println("[ACCEPT] thread: ${Thread.currentThread().name}")
                        val client = serverSocketChannel.accept()
                        client.configureBlocking(false)
                        client.register(selector, SelectionKey.OP_READ)
                    }
                }

                key.isReadable -> {
                    println("[READ] thread: ${Thread.currentThread().name}")
                    val client = key.channel() as SocketChannel
                    val read = client.asyncRead(buffer)

                    if (read > 0) {
                        buffer.flip()
                        val firstLine = Charsets.UTF_8.decode(buffer).toString().lines().firstOrNull() ?: "unknown"
                        println("[READ] request: $firstLine")
                        buffer.clear()
                        val response = "HTTP/1.1 200 OK\r\nContent-Length: 0\r\n\r\n"
                        val responseBuffer = ByteBuffer.wrap(response.toByteArray())
                        client.asyncWrite(responseBuffer)
                        client.asyncClose()
                    } else {
                        client.asyncClose()
                        println("Socket is closed. Comeback soon")
                    }
                }
            }
            iterator.remove()
        }
    }
}

suspend fun SocketChannel.asyncWrite(buffer: ByteBuffer) {
    withContext(Dispatchers.IO) {
        println("[WRITE] thread ${Thread.currentThread().name}")
        this@asyncWrite.write(buffer)
    }
}

suspend fun SocketChannel.asyncRead(buffer: ByteBuffer) =
    withContext(Dispatchers.IO) {
        this@asyncRead.read(buffer)
    }

suspend fun SocketChannel.asyncClose() {
    withContext(Dispatchers.IO) {
        println("[CLOSE] thread ${Thread.currentThread().name}")
        this@asyncClose.close()
    }
}
