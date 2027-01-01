package com.novelreader.app

import android.app.AlertDialog
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout

/** Owns the small set of actions shown in the Chapter reader menu. */
internal class ChapterReaderActions(private val host: MainActivity) {
    fun createOptionsButton(): FrameLayout {
        val button = FrameLayout(host)
        host.styleIconButton(button, false)
        button.contentDescription = "گزینه‌های Chapter"
        button.isClickable = true
        button.isFocusable = true
        host.applyPressScale(button)
        button.setOnClickListener { showOptions() }
        button.addView(
            NativeIconView(host, "menu", host.PURPLE),
            FrameLayout.LayoutParams(host.dp(24f), host.dp(24f), Gravity.CENTER)
        )
        return button
    }

    fun showOptions() {
        if (host.page != "reader" || host.chapterEditor == null) return
        val finished = host.chapterEnd
        val label = if (finished) "لغو پایان نوشتن Chapter" else "اعلام پایان نوشتن Chapter"
        val dialog = AlertDialog.Builder(host)
            .setTitle("گزینه‌های Chapter")
            .setItems(arrayOf(label)) { _, _ -> setChapterEnd(!finished) }
            .setNegativeButton("بستن", null)
            .create()
        dialog.show()
        host.styleDialogWindow(dialog)
    }

    fun setChapterEnd(finished: Boolean) {
        val chapter = host.activeChapterObject() ?: return
        val editor = host.chapterEditor ?: return
        host.chapterEnd = finished
        host.putJson(chapter, "end", finished)
        host.chapterText = editor.text.toString()
        if (finished) host.calculateAndStoreChapterEstimate(chapter, host.chapterText)
        if (!finished) {
            host.putJson(chapter, "done", false)
            host.putJson(chapter, "percent", 0)
        }
        host.updateProgress()
        if (host.saveCurrentChapter()) {
            host.toast(if (finished) "پایان نوشتن Chapter ثبت شد." else "پایان نوشتن Chapter لغو شد.")
        }
    }
}