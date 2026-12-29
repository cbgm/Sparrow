package com.cbgm.sparrow.feature.media.device

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.cbgm.sparrow.core.ui.theme.FunctionalColors
import com.cbgm.sparrow.feature.media.domain.model.CameraCaptureConfig
import com.cbgm.sparrow.feature.media.domain.model.CameraCaptureType
import com.cbgm.sparrow.feature.media.domain.model.CameraScanMode
import com.cbgm.sparrow.feature.media.domain.model.CameraScanResult
import com.cbgm.sparrow.feature.media.presentation.camera.CameraScannerControls
import com.cbgm.sparrow.feature.media.presentation.camera.ScanGuideShape
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.feature_media_qr_scanner_hint
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.readValue
import org.jetbrains.compose.resources.stringResource
import platform.AVFoundation.AVCaptureConnection
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVCaptureDeviceInput
import platform.AVFoundation.AVCaptureMetadataOutput
import platform.AVFoundation.AVCaptureMetadataOutputObjectsDelegateProtocol
import platform.AVFoundation.AVCaptureOutput
import platform.AVFoundation.AVCaptureSession
import platform.AVFoundation.AVCaptureTorchModeOff
import platform.AVFoundation.AVCaptureTorchModeOn
import platform.AVFoundation.AVCaptureVideoPreviewLayer
import platform.AVFoundation.AVLayerVideoGravityResizeAspectFill
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.AVMetadataMachineReadableCodeObject
import platform.AVFoundation.AVMetadataObjectTypeQRCode
import platform.AVFoundation.hasTorch
import platform.AVFoundation.torchMode
import platform.CoreGraphics.CGRectZero
import platform.UIKit.UIColor
import platform.UIKit.UIView
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_queue_create

@Composable
actual fun CameraScanner(
    mode: CameraScanMode,
    onResult: (CameraScanResult) -> Unit,
    modifier: Modifier,
    hint: String?,
    onDismiss: () -> Unit,
    onError: (String) -> Unit
) {
    when (mode) {
        CameraScanMode.QrCode ->
            QrCodeScanner(
                onResult = onResult,
                hint = hint ?: stringResource(Res.string.feature_media_qr_scanner_hint),
                onDismiss = onDismiss,
                modifier = modifier
            )
        // Documents are photographed with the system camera (rememberCameraScannerLauncher).
        is CameraScanMode.Document -> Box(modifier = modifier)
    }
}

@Composable
actual fun QrCodePreview(
    onScanned: (String) -> Unit,
    modifier: Modifier
) {
    QrCaptureSurface(onScanned = onScanned, modifier = modifier)
}

@Composable
actual fun rememberCameraScannerLauncher(
    onResult: (CameraScanResult) -> Unit,
    onDismissed: () -> Unit,
    onError: (String) -> Unit
): CameraScannerLauncher {
    val currentOnResult by rememberUpdatedState(onResult)
    val currentOnDismissed by rememberUpdatedState(onDismissed)
    val currentOnError by rememberUpdatedState(onError)
    var documentMode by remember { mutableStateOf(CameraScanMode.Document()) }
    var isScanningQrCode by remember { mutableStateOf(false) }
    val cameraLauncher =
        rememberCameraCaptureLauncher(
            config =
                remember(documentMode) {
                    CameraCaptureConfig(
                        allowedTypes = setOf(CameraCaptureType.PHOTO),
                        maxImageDimension = documentMode.maxImageDimension,
                        maxImageBytes = documentMode.maxImageBytes
                    )
                },
            onCaptured = { onResult(CameraScanResult.Document(it)) },
            onDismissed = onDismissed,
            onError = onError
        )
    val requestPermission =
        rememberCameraPermissionRequest(
            onPermissionGranted = { isScanningQrCode = true },
            onPermissionDenied = {
                currentOnError("Camera permission was not granted")
                currentOnDismissed()
            }
        )

    if (isScanningQrCode) {
        val dismiss = {
            isScanningQrCode = false
            currentOnDismissed()
        }
        Dialog(onDismissRequest = dismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            QrCodeScanner(
                onResult = { result ->
                    isScanningQrCode = false
                    currentOnResult(result)
                },
                hint = stringResource(Res.string.feature_media_qr_scanner_hint),
                onDismiss = dismiss,
                modifier = Modifier.fillMaxSize().background(FunctionalColors.MediaBackground)
            )
        }
    }

    return remember(cameraLauncher, requestPermission) {
        CameraScannerLauncher(
            launch = { mode ->
                when (mode) {
                    is CameraScanMode.Document -> {
                        documentMode = mode
                        cameraLauncher.launch()
                    }
                    CameraScanMode.QrCode -> requestPermission()
                }
            }
        )
    }
}

@Composable
private fun QrCodeScanner(
    onResult: (CameraScanResult) -> Unit,
    hint: String,
    onDismiss: () -> Unit,
    modifier: Modifier
) {
    var capture by remember { mutableStateOf<QrCaptureView?>(null) }
    var flashEnabled by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        QrCaptureSurface(
            onScanned = { value -> onResult(CameraScanResult.QrCode(value)) },
            modifier = Modifier.fillMaxSize(),
            onCreated = { view -> capture = view }
        )
        CameraScannerControls(
            guideShape = ScanGuideShape.QR_CODE,
            hint = hint,
            isHighlighted = false,
            isFlashEnabled = flashEnabled,
            isFlashAvailable = capture?.hasTorch == true,
            onDismiss = onDismiss,
            onToggleFlash = { capture?.let { view -> flashEnabled = view.setTorch(!flashEnabled) } }
        )
    }
}

@OptIn(ExperimentalForeignApi::class)
@Composable
private fun QrCaptureSurface(
    onScanned: (String) -> Unit,
    modifier: Modifier,
    onCreated: (QrCaptureView) -> Unit = {}
) {
    val currentOnScanned by rememberUpdatedState(onScanned)
    UIKitView(
        factory = { QrCaptureView { value -> currentOnScanned(value) }.also(onCreated) },
        modifier = modifier,
        onRelease = QrCaptureView::release
    )
}

/** The back camera's picture with QR code detection; reports the first code once. */
@OptIn(ExperimentalForeignApi::class)
private class QrCaptureView(
    onScanned: (String) -> Unit
) : UIView(frame = CGRectZero.readValue()) {
    private val session = AVCaptureSession()
    private val camera: AVCaptureDevice? = AVCaptureDevice.defaultDeviceWithMediaType(AVMediaTypeVideo)
    private val previewLayer = AVCaptureVideoPreviewLayer(session = session)
    private val delegate = QrMetadataDelegate(onScanned)
    private val sessionQueue = dispatch_queue_create("com.cbgm.sparrow.qr-scanner", null)

    val hasTorch: Boolean get() = camera?.hasTorch == true

    init {
        backgroundColor = UIColor.blackColor
        previewLayer.videoGravity = AVLayerVideoGravityResizeAspectFill
        layer.addSublayer(previewLayer)
        camera?.let { device ->
            val input = AVCaptureDeviceInput.deviceInputWithDevice(device, error = null) as? AVCaptureDeviceInput
            if (input != null && session.canAddInput(input)) session.addInput(input)
            val output = AVCaptureMetadataOutput()
            if (session.canAddOutput(output)) {
                session.addOutput(output)
                output.setMetadataObjectsDelegate(delegate, queue = dispatch_get_main_queue())
                output.metadataObjectTypes = listOf(AVMetadataObjectTypeQRCode)
            }
            dispatch_async(sessionQueue) { session.startRunning() }
        }
    }

    /** Turns the torch on or off; returns whether it is on now. */
    fun setTorch(on: Boolean): Boolean {
        val device = camera ?: return false
        if (!device.hasTorch || !device.lockForConfiguration(null)) return false
        device.torchMode = if (on) AVCaptureTorchModeOn else AVCaptureTorchModeOff
        device.unlockForConfiguration()
        return on
    }

    override fun layoutSubviews() {
        super.layoutSubviews()
        previewLayer.setFrame(bounds)
    }

    fun release() {
        dispatch_async(sessionQueue) { session.stopRunning() }
    }
}

private class QrMetadataDelegate(
    private val onScanned: (String) -> Unit
) : NSObject(),
    AVCaptureMetadataOutputObjectsDelegateProtocol {
    private var hasScanned = false

    override fun captureOutput(
        output: AVCaptureOutput,
        didOutputMetadataObjects: List<*>,
        fromConnection: AVCaptureConnection
    ) {
        if (hasScanned) return
        val value = didOutputMetadataObjects
            .firstNotNullOfOrNull { item -> (item as? AVMetadataMachineReadableCodeObject)?.stringValue }
            ?: return
        hasScanned = true
        onScanned(value)
    }
}
