import CoreImage
import CoreImage.CIFilterBuiltins
import UIKit
import Vision

/// Cuts the person out of a photo on the phone (Vision person segmentation) and puts them on
/// the same dark studio backdrop the built-in Foreheadz use: charcoal in the middle, fading to
/// near-black at the edges. Nothing leaves the device.
nonisolated enum BackgroundReplacer {
    /// Backdrop sampled from the bundled portraits: about #1E1E1E behind the head, #080808 at the corners.
    private static let centerColor = CIColor(red: 30 / 255, green: 30 / 255, blue: 30 / 255)
    private static let edgeColor = CIColor(red: 8 / 255, green: 8 / 255, blue: 8 / 255)

    /// Returns the photo on the studio backdrop, or nil when no person could be found.
    static func studioVersion(of image: UIImage) async -> UIImage? {
        guard let cgImage = image.cgImage else { return nil }
        return await Task.detached(priority: .userInitiated) { () -> UIImage? in
            guard let output = composite(cgImage) else { return nil }
            return UIImage(cgImage: output)
        }.value
    }

    private static func composite(_ cgImage: CGImage) -> CGImage? {
        let request = VNGeneratePersonSegmentationRequest()
        request.qualityLevel = .accurate
        request.outputPixelFormat = kCVPixelFormatType_OneComponent8
        do {
            try VNImageRequestHandler(cgImage: cgImage, options: [:]).perform([request])
        } catch {
            return nil
        }
        guard let maskBuffer = request.results?.first?.pixelBuffer else { return nil }

        let context = CIContext(options: [.cacheIntermediates: false])
        let original = CIImage(cgImage: cgImage)
        let extent = original.extent
        let rawMask = CIImage(cvPixelBuffer: maskBuffer)
        // Stretch the low-res mask over the photo and soften its edge a touch so hair blends in.
        let mask = rawMask
            .transformed(by: CGAffineTransform(scaleX: extent.width / rawMask.extent.width,
                                               y: extent.height / rawMask.extent.height))
            .clampedToExtent()
            .applyingGaussianBlur(sigma: max(extent.width, extent.height) / 900)
            .cropped(to: extent)

        guard coverage(of: mask, context: context) > 0.04 else { return nil }

        let gradient = CIFilter.radialGradient()
        // Core Image's origin is bottom-left: the glow sits a little above the middle, behind the head.
        gradient.center = CGPoint(x: extent.midX, y: extent.minY + extent.height * 0.58)
        gradient.radius0 = 0
        gradient.radius1 = Float(max(extent.width, extent.height) * 0.72)
        gradient.color0 = centerColor
        gradient.color1 = edgeColor
        guard let backdrop = gradient.outputImage?.cropped(to: extent) else { return nil }

        let blend = CIFilter.blendWithMask()
        blend.inputImage = original
        blend.backgroundImage = backdrop
        blend.maskImage = mask
        guard let output = blend.outputImage else { return nil }
        return context.createCGImage(output, from: extent)
    }

    /// Average mask brightness: the share of the photo that is the person.
    private static func coverage(of mask: CIImage, context: CIContext) -> Double {
        let average = CIFilter.areaAverage()
        average.inputImage = mask
        average.extent = mask.extent
        guard let output = average.outputImage else { return 0 }
        var pixel = [UInt8](repeating: 0, count: 4)
        context.render(output, toBitmap: &pixel, rowBytes: 4,
                       bounds: CGRect(x: 0, y: 0, width: 1, height: 1),
                       format: .RGBA8, colorSpace: nil)
        return Double(pixel[0]) / 255
    }
}
