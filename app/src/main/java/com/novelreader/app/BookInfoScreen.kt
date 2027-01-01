package com.novelreader.app

import android.app.AlertDialog
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min

/** Owns book details and its local display controls. */
internal class BookInfoScreen(private val host: MainActivity) {
    fun show(book: JSONObject?) {
        if (book == null) {
            host.showDashboard()
            return
        }
        host.setPage("bookInfo")
        host.activeBookId = book.optString("id")
        host.activeCollectionId = book.optString("collectionId", "other")
        host.appColumn.removeAllViews()
        host.animatePageTransition()
        host.appColumn.addView(
            host.makeHeader(
                host.displayBookTitle(book), book.optString("author"),
                "menu", "edit", Runnable { host.openDrawer() }, Runnable { host.showBookDialog(book) }, 10
            ),
            LinearLayout.LayoutParams(-1, host.dp(62f))
        )
        host.titleView?.apply {
            contentDescription = "کپی نام کتاب و نویسنده"
            setOnClickListener { host.copyBookCredits(book) }
        }
        host.subtitleView?.apply {
            contentDescription = "کپی نام کتاب و نویسنده"
            setOnClickListener { host.copyBookCredits(book) }
        }

        val scroll = ScrollView(host)
        scroll.isFillViewport = true
        scroll.isVerticalScrollBarEnabled = false
        scroll.isHorizontalScrollBarEnabled = false
        val body = LinearLayout(host)
        body.orientation = LinearLayout.VERTICAL
        // Fixed body height is 652dp; with the 62dp header the page uses 714dp total.
        body.setPadding(host.dp(18f), host.dp(12f), host.dp(18f), host.dp(16f))

        val coverFrame = FrameLayout(host)
        coverFrame.background = host.roundDrawable(host.SURFACE_ALT, Color.TRANSPARENT, 12)
        coverFrame.clipToOutline = true
        val cover = ImageView(host)
        cover.scaleType = ImageView.ScaleType.FIT_CENTER
        cover.background = host.roundDrawable(host.SURFACE_ALT, Color.TRANSPARENT, 12)
        coverFrame.addView(cover, FrameLayout.LayoutParams(-1, -1))
        val coverPlaceholder = NativeIconView(host, "book", host.PURPLE)
        coverFrame.addView(
            coverPlaceholder,
            FrameLayout.LayoutParams(host.dp(48f), host.dp(48f), Gravity.CENTER)
        )
        host.bindBookCover(cover, coverPlaceholder, book)
        val coverParams = LinearLayout.LayoutParams(host.dp(154f), host.dp(216f))
        coverParams.gravity = Gravity.CENTER_HORIZONTAL
        coverParams.bottomMargin = host.dp(12f)
        body.addView(coverFrame, coverParams)

        val chapters = book.optJSONArray("chapters")
        val chapterCount = chapters?.length() ?: 0
        val chapterStatuses = LibraryMetrics.chapterStatusCounts(book)
        val readPercent = if (chapterStatuses.total == 0) 0
            else Math.round(chapterStatuses.read * 100f / chapterStatuses.total)
        body.addView(createBookSummaryGrid(book, chapterCount, readPercent))

        val progressParams = LinearLayout.LayoutParams(-1, host.dp(6f))
        progressParams.bottomMargin = host.dp(12f)
        body.addView(createChapterStatusBar(chapterStatuses), progressParams)

        val descriptionValue = book.optString("description", "").trim()
        val descriptionLabel = host.text("توضیحات", 14, host.MUTED)
        descriptionLabel.gravity = Gravity.RIGHT
        body.addView(descriptionLabel, LinearLayout.LayoutParams(-1, host.dp(20f)))
        val description = host.text(
            descriptionValue.ifEmpty { "توضیحی ثبت نشده" },
            15,
            if (descriptionValue.isEmpty()) host.MUTED else host.TEXT
        )
        description.gravity = Gravity.RIGHT
        description.textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        description.maxLines = 3
        description.ellipsize = android.text.TextUtils.TruncateAt.END
        description.setPadding(0, 0, 0, 0)
        description.isClickable = descriptionValue.isNotEmpty()
        description.isFocusable = descriptionValue.isNotEmpty()
        if (descriptionValue.isNotEmpty()) {
            description.contentDescription = "برای مشاهده توضیحات کامل لمس کنید"
            description.setOnClickListener { showFullDescription(descriptionValue) }
        }
        body.addView(description, LinearLayout.LayoutParams(-1, host.dp(64f)))

        body.addView(createBookRatingControl(book), LinearLayout.LayoutParams(-1, -2))
        val chaptersButton = host.textButton(
            "رفتن به فهرست Chapters", "book", host.PURPLE
        ) { host.openChapters(book) }
        val chaptersButtonParams = LinearLayout.LayoutParams(-1, host.dp(48f))
        chaptersButtonParams.topMargin = host.dp(12f)
        body.addView(chaptersButton, chaptersButtonParams)

        scroll.addView(body)
        host.appColumn.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
    }

    fun createBookRatingControl(book: JSONObject): LinearLayout {
        val card = LinearLayout(host)
        card.orientation = LinearLayout.VERTICAL
        card.gravity = Gravity.CENTER
        card.setPadding(host.dp(10f), host.dp(10f), host.dp(10f), host.dp(10f))
        card.background = host.roundDrawable(host.SURFACE, 0xFF29242F.toInt(), 11)
        val stars = LinearLayout(host)
        stars.gravity = Gravity.CENTER
        stars.layoutDirection = View.LAYOUT_DIRECTION_LTR
        val starViews = mutableListOf<View>()
        for (i in 1..5) {
            val value = i
            val star = ratingStar(book.optInt("userRating", 0).coerceIn(0, 5) >= i, i)
            star.isClickable = true
            star.isFocusable = true
            star.setOnClickListener { setManualBookRating(book, value, starViews) }
            host.applyPressScale(star, .93f)
            starViews.add(star)
            stars.addView(star, LinearLayout.LayoutParams(host.dp(42f), host.dp(44f)))
        }
        val starsParams = LinearLayout.LayoutParams(-1, -2)
        card.addView(stars, starsParams)
        val reactions = LinearLayout(host).apply { gravity = Gravity.CENTER; layoutDirection = View.LAYOUT_DIRECTION_LTR }
        reactions.addView(reactionButton(book, 1, "thumb_up"), LinearLayout.LayoutParams(0, host.dp(40f), 1f).apply {
            marginStart = host.dp(4f); marginEnd = host.dp(4f)
        })
        reactions.addView(reactionButton(book, -1, "thumb_down"), LinearLayout.LayoutParams(0, host.dp(40f), 1f).apply {
            marginStart = host.dp(4f); marginEnd = host.dp(4f)
        })
        card.addView(reactions, LinearLayout.LayoutParams(-1, -2).apply { topMargin = host.dp(6f) })
        return card
    }

    private fun showFullDescription(description: String) {
        val text = host.text(description, 15, host.TEXT).apply {
            gravity = Gravity.RIGHT
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            setLineSpacing(host.dp(3f).toFloat(), 1.15f)
            setPadding(host.dp(18f), host.dp(12f), host.dp(18f), host.dp(12f))
        }
        val scroll = ScrollView(host).apply {
            isFillViewport = true
            isVerticalScrollBarEnabled = false
            addView(text, ViewGroup.LayoutParams(-1, -2))
        }
        val maxHeight = min(host.dp(420f), (host.resources.displayMetrics.heightPixels * .55f).toInt())
        val content = LinearLayout(host).apply {
            orientation = LinearLayout.VERTICAL
            addView(scroll, LinearLayout.LayoutParams(-1, maxHeight))
        }
        val dialog = AlertDialog.Builder(host)
            .setTitle("توضیحات")
            .setView(content)
            .setPositiveButton("بستن", null)
            .create()
        dialog.show()
        host.styleDialogWindow(dialog)
    }

    private fun reactionButton(book: JSONObject, reaction: Int, icon: String): View {
        val button = FrameLayout(host)
        val selected = book.optInt("bookReaction", 0) == reaction
        val iconView = NativeIconView(host, icon, if (selected) Color.WHITE else host.MUTED)
        button.addView(iconView, FrameLayout.LayoutParams(
            host.dp(22f), host.dp(22f), Gravity.CENTER
        ))
        button.tag = reaction
        styleReactionButton(button, iconView, reaction, selected)
        button.contentDescription = if (reaction > 0) "لایک" else "دیسلایک"
        button.isClickable = true
        button.isFocusable = true
        host.applyPressScale(button, .94f)
        button.setOnClickListener {
            val previous = book.optInt("bookReaction", 0)
            host.putJson(book, "bookReaction", if (previous == reaction) 0 else reaction)
            if (!host.saveLibrary()) host.putJson(book, "bookReaction", previous)
            host.bookAdapter?.notifyDataSetChanged()
            val reactions = button.parent as? LinearLayout ?: return@setOnClickListener
            for (i in 0 until reactions.childCount) {
                val sibling = reactions.getChildAt(i) as? FrameLayout ?: continue
                val siblingReaction = sibling.tag as? Int ?: continue
                val siblingIcon = sibling.getChildAt(0) as? NativeIconView ?: continue
                styleReactionButton(
                    sibling,
                    siblingIcon,
                    siblingReaction,
                    book.optInt("bookReaction", 0) == siblingReaction
                )
            }
        }
        return button
    }

    private fun styleReactionButton(button: FrameLayout, icon: NativeIconView, reaction: Int, selected: Boolean) {
        button.background = host.roundDrawable(
            if (selected && reaction > 0) MainActivity.GREEN else if (selected) MainActivity.RED else host.SURFACE_ALT,
            Color.TRANSPARENT, 9
        )
        icon.setTint(if (selected) Color.WHITE else host.MUTED)
    }

    fun showGenres(book: JSONObject?) {
        val genres = book?.optJSONArray("genres")
        val items = LinearLayout(host)
        items.orientation = LinearLayout.VERTICAL
        items.layoutDirection = View.LAYOUT_DIRECTION_RTL
        val accordion = AccordionController()
        if (genres != null) for (i in 0 until genres.length()) {
            val genre = genres.optString(i).trim()
            if (genre.isEmpty()) continue
            val detail = host.findGenreDetail(genre)
            val description = detail?.optString("description", "")?.trim().orEmpty()
            val item = LinearLayout(host).apply {
                orientation = LinearLayout.VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                setPadding(host.dp(12f), host.dp(10f), host.dp(12f), host.dp(10f))
                background = host.roundDrawable(host.SURFACE_ALT, host.themedStrokeColor(0xFF40384A.toInt()), 12)
            }
            val heading = LinearLayout(host).apply {
                gravity = Gravity.CENTER_VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            }
            val name = host.text(genre, 15, host.TEXT).apply { gravity = Gravity.RIGHT or Gravity.CENTER_VERTICAL }
            val chevron = NativeIconView(host, "chevron_down", host.PURPLE)
            heading.addView(name, LinearLayout.LayoutParams(0, -2, 1f))
            heading.addView(chevron, LinearLayout.LayoutParams(host.dp(20f), host.dp(20f)))
            item.addView(heading)
            val note = host.text(description.ifEmpty { "توضیحی برای این ژانر ثبت نشده" }, 13,
                if (description.isEmpty()) host.MUTED else host.TEXT).apply {
                gravity = Gravity.RIGHT
                setLineSpacing(host.dp(2f).toFloat(), 1.25f)
                setPadding(0, host.dp(8f), 0, host.dp(2f))
                visibility = View.GONE
            }
            item.addView(note, LinearLayout.LayoutParams(-1, -2))
            item.isClickable = true
            item.isFocusable = true
            item.setOnClickListener { accordion.toggle(note, chevron) }
            host.applyPressScale(item, .985f)
            val itemParams = LinearLayout.LayoutParams(-1, -2)
            itemParams.bottomMargin = host.dp(8f)
            items.addView(item, itemParams)
        }
        if (items.childCount == 0) {
            val empty = host.text("ژانری برای این کتاب ثبت نشده", 14, host.MUTED)
            empty.gravity = Gravity.CENTER
            items.addView(empty, LinearLayout.LayoutParams(-1, host.dp(64f)))
        }
        val scroll = ScrollView(host)
        scroll.isFillViewport = false
        scroll.isVerticalScrollBarEnabled = false
        scroll.isHorizontalScrollBarEnabled = false
        scroll.addView(items, ViewGroup.LayoutParams(-1, -2))
        val padded = LinearLayout(host)
        padded.gravity = Gravity.CENTER_HORIZONTAL
        padded.setPadding(host.dp(20f), host.dp(8f), host.dp(20f), host.dp(8f))
        val maxHeight = min(host.dp(460f), (host.resources.displayMetrics.heightPixels * .58f).toInt())
        padded.addView(scroll, LinearLayout.LayoutParams(-1, maxHeight))
        val dialog = AlertDialog.Builder(host)
            .setTitle("ژانرهای کتاب")
            .setView(padded)
            .setPositiveButton("بستن", null)
            .create()
        dialog.show()
        host.styleDialogWindow(dialog)
    }

    private fun createBookSummaryGrid(book: JSONObject, chapterCount: Int, readPercent: Int): LinearLayout {
        val grid = LinearLayout(host).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val genres = book.optJSONArray("genres")
        val genreSummary = if (genres == null || genres.length() == 0) "—" else
            (0 until genres.length()).map { genres.optString(it).trim() }
                .filter { it.isNotEmpty() }.joinToString("، ").ifEmpty { "—" }
        val numbered = book.optString("collectionId", "other") != "other"
        addSummaryRow(
            grid,
            summaryCard("ژانرها", genreSummary) { showGenres(book) },
            summaryCard("شماره", if (numbered) host.seriesBookNumber(book).toString() else "—")
        )
        addSummaryRow(
            grid,
            summaryCard("فصل‌ها", chapterCount.toString()),
            summaryCard("خوانده‌شده", "$readPercent٪")
        )
        return grid
    }

    private fun createChapterStatusBar(statuses: LibraryMetrics.ChapterStatusCounts): View {
        val counts = intArrayOf(statuses.unwritten, statuses.writtenUnread, statuses.read)
        val colors = intArrayOf(host.PURPLE, host.SECONDARY_ACCENT, MainActivity.GREEN)
        return object : View(host) {
            private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

            override fun onDraw(canvas: Canvas) {
                super.onDraw(canvas)
                if (width <= 0 || height <= 0) return
                val bounds = RectF(0f, 0f, width.toFloat(), height.toFloat())
                val radius = bounds.height() / 2f
                paint.color = host.SURFACE_ALT
                canvas.drawRoundRect(bounds, radius, radius, paint)
                if (statuses.total == 0) return

                val save = canvas.save()
                canvas.clipPath(Path().apply {
                    addRoundRect(bounds, radius, radius, Path.Direction.CW)
                })
                var left = 0f
                for (index in counts.indices) {
                    val right = if (index == counts.lastIndex) width.toFloat()
                        else left + width * counts[index].toFloat() / statuses.total
                    if (counts[index] > 0 && right > left) {
                        paint.color = colors[index]
                        canvas.drawRect(left, 0f, right, height.toFloat(), paint)
                    }
                    left = right
                }
                canvas.restoreToCount(save)
            }
        }.apply {
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            contentDescription = "فصل‌های نوشته‌نشده: ${statuses.unwritten}، " +
                "نوشته‌شده و خوانده‌نشده: ${statuses.writtenUnread}، " +
                "خوانده‌شده: ${statuses.read}"
        }
    }

    private fun addSummaryRow(grid: LinearLayout, first: View, second: View) {
        val row = LinearLayout(host).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        fun cardParams() = LinearLayout.LayoutParams(0, host.dp(56f), 1f).apply {
            marginStart = host.dp(3f)
            marginEnd = host.dp(3f)
        }
        row.addView(first, cardParams())
        row.addView(second, cardParams())
        grid.addView(row, LinearLayout.LayoutParams(-1, -2).apply {
            bottomMargin = host.dp(6f)
        })
    }

    private fun summaryCard(label: String, value: String, onClick: (() -> Unit)? = null): View {
        val card = LinearLayout(host).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(host.dp(10f), host.dp(6f), host.dp(10f), host.dp(6f))
            background = host.roundDrawable(host.SURFACE, 0xFF29242F.toInt(), 11)
        }
        card.addView(host.text(label, 11, host.MUTED).apply {
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        })
        card.addView(host.text(value, 13, host.TEXT).apply {
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        })
        if (onClick != null) {
            card.contentDescription = "نمایش همهٔ ژانرهای کتاب"
            card.isClickable = true
            card.isFocusable = true
            card.setOnClickListener { onClick() }
            host.applyPressScale(card, .98f)
        }
        return card
    }

    private fun setManualBookRating(book: JSONObject, rating: Int, stars: List<View>) {
        val previous = book.optInt("userRating", 0)
        host.putJson(book, "userRating", rating)
        if (!host.saveLibrary()) host.putJson(book, "userRating", previous)
        val savedRating = book.optInt("userRating", 0).coerceIn(0, 5)
        host.rebuildRecommendationWeights()
        host.persistRecommendationState()
        for (i in stars.indices) {
            stars[i].isSelected = i < savedRating
            stars[i].invalidate()
        }
    }

    private fun ratingStar(selected: Boolean, rating: Int): View {
        val star = object : View(host) {
            private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

            override fun onDraw(canvas: Canvas) {
                super.onDraw(canvas)
                val outer = min(width, height) * .39f
                val inner = outer * .48f
                val centerX = width / 2f
                val centerY = height / 2f
                val xs = FloatArray(10)
                val ys = FloatArray(10)
                for (i in 0 until 10) {
                    val angle = -Math.PI / 2 + i * Math.PI / 5
                    val radius = if (i % 2 == 0) outer else inner
                    xs[i] = centerX + kotlin.math.cos(angle).toFloat() * radius
                    ys[i] = centerY + kotlin.math.sin(angle).toFloat() * radius
                }
                val path = Path()
                path.moveTo(xs[0] + (xs[9] - xs[0]) * .18f, ys[0] + (ys[9] - ys[0]) * .18f)
                for (i in 0 until 10) {
                    val next = (i + 1) % 10
                    val previous = (i + 9) % 10
                    val beforeX = xs[i] + (xs[previous] - xs[i]) * .18f
                    val beforeY = ys[i] + (ys[previous] - ys[i]) * .18f
                    val afterX = xs[i] + (xs[next] - xs[i]) * .18f
                    val afterY = ys[i] + (ys[next] - ys[i]) * .18f
                    path.lineTo(beforeX, beforeY)
                    path.quadTo(xs[i], ys[i], afterX, afterY)
                }
                path.close()
                val filled = isSelected
                paint.color = if (filled) Color.rgb(255, 193, 7) else host.MUTED
                paint.style = if (filled) Paint.Style.FILL else Paint.Style.STROKE
                paint.strokeWidth = host.dp(1.8f).toFloat()
                paint.strokeJoin = Paint.Join.ROUND
                canvas.drawPath(path, paint)
            }
        }
        star.isSelected = selected
        star.contentDescription = "$rating از 5"
        star.isClickable = true
        star.isFocusable = true
        return star
    }
}
