package com.optimum.telesamsung

import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Recherche des Samsung Smart TV du réseau local (port 8002 ouvert). */
object NetworkScan {

    /** Préfixe du réseau local, par exemple "192.168.1". */
    fun localPrefix(): String? {
        try {
            val ifaces = NetworkInterface.getNetworkInterfaces() ?: return null
            for (ni in ifaces) {
                if (!ni.isUp || ni.isLoopback) continue
                for (addr in ni.inetAddresses) {
                    if (addr is Inet4Address && addr.isSiteLocalAddress) {
                        return addr.hostAddress?.substringBeforeLast('.')
                    }
                }
            }
        } catch (_: Exception) {
        }
        return null
    }

    /** À appeler hors du thread principal. */
    fun scan(): List<String> {
        val prefix = localPrefix() ?: return emptyList()
        val pool = Executors.newFixedThreadPool(48)
        val found = java.util.Collections.synchronizedList(mutableListOf<String>())
        for (i in 1..254) {
            val ip = "$prefix.$i"
            pool.execute {
                try {
                    Socket().use { s ->
                        s.connect(InetSocketAddress(ip, 8002), 450)
                        found.add(ip)
                    }
                } catch (_: Exception) {
                }
            }
        }
        pool.shutdown()
        pool.awaitTermination(25, TimeUnit.SECONDS)
        return found.sortedBy { it.substringAfterLast('.').toInt() }
    }
}
