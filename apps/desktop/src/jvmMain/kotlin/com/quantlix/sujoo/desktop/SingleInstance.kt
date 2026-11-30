package com.quantlix.sujoo.desktop

import java.net.StandardProtocolFamily
import java.net.UnixDomainSocketAddress
import java.nio.channels.FileChannel
import java.nio.channels.FileLock
import java.nio.channels.ServerSocketChannel
import java.nio.channels.SocketChannel
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import kotlin.concurrent.thread

// Held for the life of the process: the lock is released when its channel is collected.
private var instanceLock: FileLock? = null

/**
 * True when this process is the only Sujoo for this user; it then calls [onSecondLaunch] each time another one is started.
 * False when one is already running, after asking it to show its window. The hand-off is a Unix-domain socket in the data folder,
 * so no network port is ever opened.
 */
fun singleInstance(
    dir: Path,
    onSecondLaunch: () -> Unit,
): Boolean {
    val address = UnixDomainSocketAddress.of(dir.resolve("show.sock"))
    instanceLock = FileChannel.open(dir.resolve("lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE).tryLock()
    if (instanceLock == null) {
        runCatching { SocketChannel.open(address).close() }
        return false
    }
    Files.deleteIfExists(address.path)
    val server = ServerSocketChannel.open(StandardProtocolFamily.UNIX).bind(address)
    thread(isDaemon = true, name = "sujoo-single-instance") {
        while (true) {
            runCatching { server.accept().close() }.onFailure { return@thread }
            onSecondLaunch()
        }
    }
    return true
}
