// Built with BFB.AI
package com.bfbai.superhub

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import com.bfbai.superhub.service.ClipboardAccessibilityService
import com.bfbai.superhub.utils.HistoryRepository
import com.bfbai.superhub.utils.PrivacyPolicy

class ProcessTextActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (intent.action != Intent.ACTION_PROCESS_TEXT) {
            finish()
            return
        }

        HistoryRepository.init(this)
        val text = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
        if (text.isNullOrBlank()) {
            Toast.makeText(this, "مفيش نص صالح للحفظ", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        val sourcePackage = referrer?.host?.takeIf { it.isNotBlank() && it != packageName }
        if (!PrivacyPolicy.allowsCapture(sourcePackage)) {
            Toast.makeText(this, "تم تجاهل النص لأن مصدره مستثنى أو غير مسموح", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        val source = sourcePackage?.let { pkg ->
            try {
                packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
            } catch (_: Exception) {
                "نص محدد"
            }
        } ?: "نص محدد"

        val saved = HistoryRepository.addIfAccepted(
            text = text,
            source = source,
            pkg = sourcePackage,
            captureEligible = true
        )
        if (saved) {
            ClipboardAccessibilityService.instance?.popShelf()
            Toast.makeText(this, "تم الحفظ في HubSync", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "تعذر حفظ النص أو أنه غير صالح", Toast.LENGTH_SHORT).show()
        }
        finish()
    }
}
