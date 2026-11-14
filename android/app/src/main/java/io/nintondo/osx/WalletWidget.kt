package io.nintondo.osx

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.text.format.DateUtils
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.math.BigDecimal

/**
 * Home-screen wallet widget: balance, latest payment and a receive QR code.
 * Data is written by the app (hooks/useWidgetCommunication.ts) into the shared preferences below.
 */
class WalletWidget : AppWidgetProvider() {

    companion object {
        private const val TAG = "WalletWidget"
        private const val SHARED_PREF_NAME = "group.io.bluewallet.bluewallet"
        private const val KEY_BALANCE = "WidgetCommunicationAllWalletsSatoshiBalance"
        private const val KEY_LATEST_TX = "WidgetCommunicationAllWalletsLatestTransactionTime"
        private const val KEY_DISPLAY_ALLOWED = "WidgetCommunicationDisplayBalanceAllowed"
        private const val KEY_LABEL = "WidgetCommunicationWalletLabel"
        private const val KEY_ADDRESS = "WidgetCommunicationReceiveAddress"
        private const val UNCONFIRMED = "WidgetCommunicationLatestTransactionIsUnconfirmed"
        private const val UNIT = "NINTONDO"

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, WalletWidget::class.java))
            ids.forEach { update(context, manager, it) }
        }

        fun update(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_wallet)
            try {
                val prefs = context.getSharedPreferences(SHARED_PREF_NAME, Context.MODE_PRIVATE)
                val allowed = prefs.getString(KEY_DISPLAY_ALLOWED, "1") != "0"
                val label = prefs.getString(KEY_LABEL, "") ?: ""
                val address = prefs.getString(KEY_ADDRESS, "") ?: ""
                val sats = prefs.getString(KEY_BALANCE, "0")?.toLongOrNull() ?: 0L
                val latest = prefs.getString(KEY_LATEST_TX, "0") ?: "0"

                views.setTextViewText(R.id.wallet_label, if (label.isNotEmpty()) label else "Nintondo OSX")
                if (allowed && label.isNotEmpty()) {
                    val amount = BigDecimal.valueOf(sats).movePointLeft(8).stripTrailingZeros().toPlainString()
                    views.setTextViewText(R.id.wallet_balance, "$amount $UNIT")
                    views.setTextViewText(R.id.wallet_latest, latestText(context, latest))
                } else {
                    views.setTextViewText(R.id.wallet_balance, "••••")
                    views.setTextViewText(R.id.wallet_latest, context.getString(R.string.wallet_widget_open_app))
                }

                val qr = if (allowed && address.isNotEmpty()) qrBitmap(address, 300) else null
                if (qr != null) {
                    views.setImageViewBitmap(R.id.wallet_qr, qr)
                    views.setViewVisibility(R.id.wallet_qr, View.VISIBLE)
                } else {
                    views.setViewVisibility(R.id.wallet_qr, View.GONE)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to update wallet widget", e)
            }

            val open = Intent(context, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP }
            val pending = PendingIntent.getActivity(context, widgetId, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.wallet_widget_root, pending)
            manager.updateAppWidget(widgetId, views)
        }

        private fun latestText(context: Context, latest: String): String {
            if (latest == UNCONFIRMED) return context.getString(R.string.wallet_widget_pending)
            val millis = latest.toLongOrNull() ?: 0L
            if (millis <= 0L) return context.getString(R.string.wallet_widget_no_payments)
            val rel = DateUtils.getRelativeTimeSpanString(millis, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS)
            return context.getString(R.string.wallet_widget_latest, rel)
        }

        private fun qrBitmap(text: String, size: Int): Bitmap? = try {
            val hints = mapOf(EncodeHintType.MARGIN to 1)
            val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints)
            val pixels = IntArray(size * size)
            for (y in 0 until size) for (x in 0 until size) {
                pixels[y * size + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
            }
            Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        } catch (e: Exception) {
            Log.e(TAG, "QR generation failed", e)
            null
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { update(context, appWidgetManager, it) }
    }
}
