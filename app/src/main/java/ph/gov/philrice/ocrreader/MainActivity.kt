package ph.gov.philrice.ocrreader

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import ph.gov.philrice.ocrreader.ui.OcrApp
import ph.gov.philrice.ocrreader.ui.theme.OcrReaderTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            OcrReaderTheme {
                OcrApp()
            }
        }
    }
}
