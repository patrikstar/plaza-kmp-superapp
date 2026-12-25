package io.github.patrikstar.plaza.app.demophotos

import io.github.patrikstar.plaza.app.demo.DemoPhotos
import io.github.patrikstar.plaza.app.demophotos.resources.Res

/** From the app's own files, so the demo needs no network for them. */
public class ResourceDemoPhotos : DemoPhotos {
    override suspend fun read(id: String): ByteArray = Res.readBytes("files/$id.webp")
}
