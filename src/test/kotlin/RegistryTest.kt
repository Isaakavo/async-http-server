import org.junit.jupiter.api.Disabled

/**
 * Step 4 — Connection Registry
 *
 * These tests define the expected behavior of the ConcurrentHashMap registry.
 * They are disabled until the registry is implemented in the server code.
 *
 * Implementation guide:
 *   - Add a ConcurrentHashMap<SocketChannel, ConnectionState> accessible to the server
 *   - Register each connection on accept (before launching handleConnection)
 *   - Remove the entry in a finally block inside handleConnection (covers normal close, exception, and EOF)
 *
 * See vault notes: [[The Mapping Layer and Visibility]], [[ConcurrentHashMap and Lock Striping]],
 * [[Resource Lifecycle and Leaks]], [[The Close Signal]]
 */
@Disabled("Step 4 — implement the ConnectionRegistry to make these pass")
class RegistryTest {

    @org.junit.jupiter.api.Test
    fun `registry contains one entry while connection is active`() {
        // Setup: create registry, accept one connection, launch handleConnection
        // Assert: registry.size == 1 while handler is suspended at awaitReadable
        // Teardown: allow handler to complete, assert registry.size == 0
        TODO("Implement after adding registry to the server")
    }

    @org.junit.jupiter.api.Test
    fun `registry removes entry after connection closes normally`() {
        // Setup: write a valid request, run handleConnection to completion
        // Assert: after handler returns, registry.size == 0
        // Why: every register must have a matching remove or memory leaks accumulate
        TODO()
    }

    @org.junit.jupiter.api.Test
    fun `registry removes entry when handler throws an exception`() {
        // Setup: force handleConnection to throw (e.g. inject a bad channel)
        // Assert: registry.size == 0 after the exception
        // Why: the finally block must run cleanup even on failure paths
        TODO()
    }

    @org.junit.jupiter.api.Test
    fun `registry removes entry on EOF (client disconnects before sending data)`() {
        // Setup: close the client channel before writing anything, run handleConnection
        // Assert: read returns -1, registry entry is removed
        // Why: silent disconnects are the most common leak source in production
        TODO()
    }

    @org.junit.jupiter.api.Test
    fun `registry removes entry when coroutine is cancelled at awaitReadable`() {
        // Setup: launch handleConnection without writing data (suspends at awaitReadable)
        // Cancel the coroutine
        // Assert: invokeOnCancellation fires, registry entry is removed, channel is closed
        // Why: clients that connect but never send data must not leak registry entries
        TODO()
    }

    @org.junit.jupiter.api.Test
    fun `registry is consistent under concurrent accept and close`() {
        // Setup: accept 10 connections simultaneously via supervisorScope
        // Write valid requests for all 10 so they all complete
        // Assert: after all handlers finish, registry.size == 0
        // Why: the selector thread writes (register) and handler threads read/remove concurrently
        //      — ConcurrentHashMap must guarantee no lost removes or phantom entries
        TODO()
    }
}
