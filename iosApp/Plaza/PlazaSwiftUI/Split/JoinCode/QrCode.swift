import CoreImage.CIFilterBuiltins
import PlazaDesignSystem
import SwiftUI

/// Dark on light with a margin in either theme: many scanners don't read an inverted one.
struct QrCode: View {
    let text: String

    var body: some View {
        picture
            // One pixel for each module of the code: it has to grow without blurring.
            .interpolation(.none)
            .resizable()
            .scaledToFit()
            .padding(PlazaSpacing.lg)
            .background(.white, in: RoundedRectangle(cornerRadius: PlazaRadius.lg, style: .continuous))
            .frame(maxWidth: 320)
    }

    private var picture: Image {
        let filter = CIFilter.qrCodeGenerator()
        filter.message = Data(text.utf8)
        guard let code = filter.outputImage,
              let image = CIContext().createCGImage(code, from: code.extent)
        else { return Image(systemName: "qrcode") }
        return Image(decorative: image, scale: 1)
    }
}
