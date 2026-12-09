package az.healthchecker.barcode

import az.healthchecker.R
import com.journeyapps.barcodescanner.CaptureActivity
import com.journeyapps.barcodescanner.DecoratedBarcodeView

/** The camera for QR codes (receipts, links): a square frame instead of the wide barcode window with its laser line. */
class QrCaptureActivity:CaptureActivity() {
    override fun initializeContent():DecoratedBarcodeView {
        setContentView(R.layout.qr_capture)
        return findViewById(R.id.zxing_barcode_scanner)
    }
}
