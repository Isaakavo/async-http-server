import java.net.InetSocketAddress
import java.nio.channels.SocketChannel
import java.nio.channels.ServerSocketChannel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.nio.channels.Selector
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume

/**
 * Creates a pair of connected SocketChannels (clientSide, serverSide).
 * The serverSide is configured non-blocking, ready to be registered with a Selector.
 * Data written to clientSide is readable from serverSide and vice versa.
 */
fun createConnectedPair(): Pair<SocketChannel, SocketChannel> {
    val server = ServerSocketChannel.open().apply {
        bind(InetSocketAddress("localhost", 0))
    }
    val clientSide = SocketChannel.open(server.localAddress)
    val serverSide = server.accept().apply {
        configureBlocking(false)
    }
    server.close()
    return clientSide to serverSide
}

/**
 * Launches a minimal selector loop that only handles OP_READ resumptions.
 * Mirrors the readable branch of runSelectorLoop for use in tests.
 */
fun CoroutineScope.launchTestSelectorLoop(selector: Selector): Job =
    launch(Dispatchers.IO) {
        while (isActive) {
            selector.select(100)
            val iter = selector.selectedKeys().iterator()
            while (iter.hasNext()) {
                val key = iter.next()
                iter.remove()
                if (key.isReadable) {
                    val cont = key.attachment() as? Continuation<Unit>
                    key.interestOps(0)
                    key.attach(null)
                    cont?.resume(Unit)
                }
            }
        }
    }
