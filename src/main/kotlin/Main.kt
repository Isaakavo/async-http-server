import java.net.InetSocketAddress
import java.nio.ByteBuffer
import java.nio.channels.SelectionKey
import java.nio.channels.Selector
import java.nio.channels.ServerSocketChannel
import java.nio.channels.SocketChannel

fun main() {
    val selector = Selector.open()
    val serverSocketChannel = ServerSocketChannel.open()
    val serverSocket = serverSocketChannel.socket()
    val buffer = ByteBuffer.allocate(256)

    serverSocketChannel.configureBlocking(false)
    serverSocket.bind(InetSocketAddress(8080))
    serverSocketChannel.register(selector, SelectionKey.OP_ACCEPT)

    while (true) {
        println("Server listening on 8080")
        selector.select()
        println("Selecting...")
        val keys = selector.selectedKeys()
        val iterator = keys.iterator()
        while (iterator.hasNext()) {
            val key = iterator.next()
            when {
                key.isAcceptable -> {
                    val client = serverSocketChannel.accept()
                    client.configureBlocking(false)
                    client.register(selector, SelectionKey.OP_READ)
                }
                key.isReadable -> {
                    val client = key.channel() as SocketChannel
                    val read = client.read(buffer)

                    if (read > 0) {
                        buffer.flip()
                        client.write(buffer)
                        buffer.clear()
                    } else {
                        client.close()
                        println("Socket is closed. Comeback soon")
                    }
                }
            }
            iterator.remove()
        }
    }
}
