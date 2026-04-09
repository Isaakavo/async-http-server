import java.lang.invoke.MethodHandles.loop
import java.net.InetSocketAddress
import java.nio.channels.SelectionKey
import java.nio.channels.Selector
import java.nio.channels.ServerSocketChannel


fun main() {
    val selector = Selector.open()
    val serverSocketChannel = ServerSocketChannel
        .open()
    serverSocketChannel.configureBlocking(false)

    val serverSocket = serverSocketChannel.socket()
    serverSocket.bind(InetSocketAddress(8080))
    serverSocketChannel.register(selector, SelectionKey.OP_ACCEPT)

    while(true) {
        println("Server listening on 8080")
        selector.select()
        println("Selecting...")
    }
}