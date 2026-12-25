package io.github.patrikstar.plaza.app.demo

/** Photos of what is for sale when a demo starts. The assemblers bring them: they are files, and this module is pure Kotlin. */
public fun interface DemoPhotos {
    /** The WebP file of one of [demoPhotoIds], or `null` in an app that has no marketplace yet. */
    public suspend fun read(id: String): ByteArray?
}

/** Every photo a demo needs. */
public val demoPhotoIds: Set<String> = setOf("bike", "lamp", "headphones", "books", "sofa", "camera", "blocks")
