package io.github.patrikstar.plaza.core.network

/** The Mac's own server: the simulator shares its `localhost`. A real address comes with the first deployment. */
public fun iosServerAddress(): ServerAddress = ServerAddress("http://localhost:8080")
