package com.vkmint.android.dialog

import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatDialog
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import androidx.core.net.toUri
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.android.material.textview.MaterialTextView
import com.vkmint.android.R
import com.vkmint.android.settings.theme.ThemesController
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Диалог жалобы в оформлении официального приложения ВКонтакте:
 * выбор причины -> уточнение и комментарий -> отправка.
 */
class ReportDialog(
    context: Context,
    private val target: Target,
    private val preview: String?,
    private val onSend: (Result) -> Unit
) : AppCompatDialog(context, ThemesController.currentStyle()) {

    enum class Target {
        POST, COMMENT, COMMUNITY, USER
    }

    data class Result(
        val legacyReason: Int,
        val ownerType: String,
        val details: String?
    )

    private class Reason(
        val titleRes: Int,
        val legacyReason: Int,
        val ownerType: String,
        val questionRes: Int = R.string.report_on_what,
        val options: List<Int> = emptyList(),
        val descriptionRes: Int? = null,
        val requireOption: Boolean = false
    )

    private val dp = context.resources.displayMetrics.density
    private fun px(value: Int) = (value * dp).roundToInt()

    private val reasons: List<Reason>
        get() = when (target) {
            Target.POST -> listOf(
                Reason(
                    R.string.report_r_spam,
                    0,
                    "spam",
                    descriptionRes = R.string.report_spam_description
                ),
                Reason(
                    R.string.report_r_restricted_product,
                    0,
                    "advertisement",
                    options = restrictedOptions
                ),
                Reason(R.string.report_r_fraud, 0, "spam", options = fraudOptions),
                Reason(R.string.report_r_violence, 3, "insult", options = violenceOptions),
                Reason(R.string.report_r_adult, 5, "porn", options = adultOptions),
                Reason(R.string.report_r_not_interested, 5, "porn"),
                Reason(R.string.report_r_ip, 0, "advertisement")
            )

            Target.COMMENT -> listOf(
                Reason(
                    R.string.report_r_spam,
                    0,
                    "spam",
                    descriptionRes = R.string.report_spam_description
                ),
                Reason(
                    R.string.report_r_restricted_product,
                    0,
                    "advertisement",
                    options = restrictedOptions
                ),
                Reason(R.string.report_r_fraud, 0, "spam", options = fraudOptions),
                Reason(R.string.report_r_violence, 3, "insult", options = violenceOptions),
                Reason(R.string.report_r_adult, 5, "porn", options = adultOptions),
                Reason(R.string.report_r_ip, 0, "advertisement")
            )

            Target.COMMUNITY -> listOf(
                Reason(
                    R.string.report_r_spam,
                    0,
                    "spam",
                    descriptionRes = R.string.report_spam_description
                ),
                Reason(
                    R.string.report_r_restricted_product,
                    0,
                    "advertisement",
                    options = restrictedOptions
                ),
                Reason(R.string.report_r_fraud, 0, "spam", options = fraudOptions),
                Reason(
                    R.string.report_r_suspicious_activity,
                    0,
                    "spam",
                    options = listOf(R.string.report_sub_theme_change)
                ),
                Reason(R.string.report_r_violence, 3, "insult", options = violenceOptions),
                Reason(R.string.report_r_adult, 5, "porn", options = adultOptions),
                Reason(R.string.report_r_other, 0, "spam", requireOption = true),
                Reason(R.string.report_r_ip, 0, "advertisement")
            )

            Target.USER -> listOf(
                Reason(R.string.report_r_fake_profile, 0, "spam"),
                Reason(
                    R.string.report_r_spam,
                    0,
                    "spam",
                    descriptionRes = R.string.report_spam_description
                ),
                Reason(
                    R.string.report_r_restricted_product,
                    0,
                    "advertisement",
                    options = restrictedOptions
                ),
                Reason(R.string.report_r_fraud, 0, "spam", options = fraudOptions),
                Reason(R.string.report_r_violence, 3, "insult", options = violenceOptions),
                Reason(R.string.report_r_adult, 5, "porn", options = adultOptions),
                Reason(R.string.report_r_other, 0, "spam", requireOption = true)
            )
        }

    private val restrictedOptions = listOf(
        R.string.report_sub_weapon,
        R.string.report_sub_drugs,
        R.string.report_sub_prostitution,
        R.string.report_r_other
    )
    private val fraudOptions = listOf(
        R.string.report_sub_misleading,
        R.string.report_sub_fraud,
        R.string.report_sub_cybercrime
    )
    private val violenceOptions = listOf(
        R.string.report_sub_violence_people,
        R.string.report_sub_insults,
        R.string.report_sub_suicide,
        R.string.report_sub_extremism,
        R.string.report_sub_bullying,
        R.string.report_sub_hate
    )
    private val adultOptions = listOf(
        R.string.report_sub_porn,
        R.string.report_sub_child_porn
    )

    private val root = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundColor(
            resolveColor(
                android.R.attr.colorBackground,
                R.color.report_background_fallback
            )
        )
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
    }
    private val header = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        val h = px(56)
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            h
        )
        setPadding(px(4), 0, px(4), 0)
    }
    private val leftButton = MaterialTextView(context).apply {
        textSize = 16f
        isAllCaps = false
        gravity = Gravity.START or Gravity.CENTER_VERTICAL
        setTextColor(resolveColor(android.R.attr.colorAccent, R.color.report_accent_fallback))
        setPadding(px(12), px(10), px(12), px(10))
        layoutParams = LinearLayout.LayoutParams(
            px(120),
            ViewGroup.LayoutParams.MATCH_PARENT
        )
    }
    private val titleView = MaterialTextView(context).apply {
        textSize = 18f
        setTypeface(null, Typeface.BOLD)
        setTextColor(resolveColor(android.R.attr.textColorPrimary, R.color.report_text_fallback))
        gravity = Gravity.CENTER
        layoutParams = LinearLayout.LayoutParams(
            0,
            ViewGroup.LayoutParams.MATCH_PARENT,
            1f
        )
    }
    private val contentContainer = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            0,
            1f
        )
    }
    private var selectedReason: Reason? = null
    private var selectedOption: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window?.apply {
            setLayout(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT
            )
            setDimAmount(0f)
        }
        header.addView(leftButton)
        header.addView(titleView)
        val rightSpace = View(context)
        rightSpace.layoutParams = LinearLayout.LayoutParams(
            px(80),
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        header.addView(rightSpace)
        root.addView(header)
        root.addView(contentContainer)
        setContentView(root)
        leftButton.setOnClickListener { if (selectedReason != null) showStep1() else dismiss() }
        showStep1()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (selectedReason != null) {
                    showStep1()
                } else {
                    cancel()
                }
            }
        })

        ViewCompat.setOnApplyWindowInsetsListener(root) { v, windowInsets ->
            val insets =
                windowInsets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val imeFixedBottom =
                if (windowInsets.isVisible(WindowInsetsCompat.Type.ime())) max(
                    windowInsets.getInsets(
                        WindowInsetsCompat.Type.ime()
                    ).bottom, insets.bottom
                ) else insets.bottom
            v.setPadding(
                insets.left, insets.top,
                insets.right,
                imeFixedBottom
            )
            WindowInsetsCompat.CONSUMED
        }
    }

    internal fun showStep1() {
        selectedReason = null
        selectedOption = null
        leftButton.setText(R.string.report_cancel)
        titleView.setText(R.string.report)
        contentContainer.removeAllViews()

        val scroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        val list = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        if (!preview.isNullOrBlank()) {
            val previewView = MaterialTextView(context).apply {
                text = preview
                maxLines = 3
                textSize = 14f
                setTextColor(
                    resolveColor(
                        android.R.attr.textColorSecondary,
                        R.color.report_muted_fallback
                    )
                )
                setPadding(px(16), px(12), px(16), px(12))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(px(16), px(12), px(16), px(8)) }
            }
            list.addView(previewView)
        }

        list.addView(sectionTitle(context.getString(questionRes())))

        reasons.forEachIndexed { index, reason ->
            val row = rowView(context.getString(reason.titleRes)) {
                showStep2(reason)
            }
            list.addView(row)
            if (index != reasons.lastIndex) {
                list.addView(divider())
            }
        }

        val rules = MaterialTextView(context).apply {
            text = context.getString(R.string.report_rules_link)
            textSize = 14f
            setTextColor(resolveColor(android.R.attr.colorAccent, R.color.report_accent_fallback))
            setPadding(px(16), px(20), px(16), px(24))
            setOnClickListener {
                context.startActivity(Intent(Intent.ACTION_VIEW, "https://vk.com/rules".toUri()))
            }
        }
        list.addView(rules)
        scroll.addView(list)
        contentContainer.addView(scroll)
    }

    private fun showStep2(reason: Reason) {
        selectedReason = reason
        selectedOption = null
        leftButton.setText(R.string.report_back)
        titleView.text = context.getString(reason.titleRes)
        contentContainer.removeAllViews()

        val scroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        val list = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val question = reason.descriptionRes ?: reason.questionRes
        list.addView(sectionTitle(context.getString(question)))
        if (reason.requireOption) {
            list.addView(sectionTitle(context.getString(R.string.report_on_what)))
        }

        lateinit var sendButton: MaterialButton
        lateinit var commentInput: MaterialAutoCompleteTextView
        fun updateSendButton() {
            sendButton.isEnabled = when {
                reason.requireOption -> !commentInput.text.isNullOrBlank()
                reason.options.isNotEmpty() || reason.descriptionRes != null ->
                    !selectedOption.isNullOrBlank() || !commentInput.text.isNullOrBlank()

                else -> true
            }
        }

        val optionsViews = mutableListOf<TextView>()
        if (reason.options.isNotEmpty()) {
            reason.options.forEachIndexed { index, optionRes ->
                val optionText = context.getString(optionRes)
                val row = MaterialTextView(context).apply {
                    text = optionText
                    textSize = 16f
                    setTextColor(
                        resolveColor(
                            android.R.attr.textColorPrimary,
                            R.color.report_text_fallback
                        )
                    )
                    setPadding(px(16), px(14), px(16), px(14))
                    setBackgroundResource(resolveAttrRef(android.R.attr.selectableItemBackground))
                    setOnClickListener {
                        selectedOption = optionText
                        optionsViews.forEach { v ->
                            if (v.text == optionText) {
                                val icon = ContextCompat.getDrawable(
                                    context, com.vkmint.common.R.drawable.check
                                )?.mutate()
                                icon?.let {
                                    DrawableCompat.setTint(
                                        it,
                                        resolveColor(
                                            android.R.attr.colorAccent,
                                            R.color.report_accent_fallback
                                        )
                                    )
                                }
                                v.setCompoundDrawablesWithIntrinsicBounds(null, null, icon, null)
                            } else {
                                v.setCompoundDrawablesWithIntrinsicBounds(null, null, null, null)
                            }
                        }
                        updateSendButton()
                    }
                    compoundDrawablePadding = px(12)
                }
                optionsViews.add(row)
                list.addView(row)
                if (index != reason.options.lastIndex) list.addView(divider())
            }
            list.addView(divider())
        }
        list.addView(
            sectionTitle(
                context.getString(
                    if (reason.requireOption) R.string.report_sub_comment
                    else R.string.report_comment_hint
                )
            )
        )

        commentInput = MaterialAutoCompleteTextView(context).apply {
            hint = context.getString(
                if (reason.requireOption) R.string.report_sub_comment
                else R.string.report_comment_hint
            )
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 2
            textSize = 15f
            setTextColor(
                resolveColor(
                    android.R.attr.textColorPrimary,
                    R.color.report_text_fallback
                )
            )
            setHintTextColor(
                resolveColor(
                    android.R.attr.textColorHint,
                    R.color.report_muted_fallback
                )
            )
            setPadding(px(16), px(12), px(16), px(16))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        list.addView(commentInput)

        val help = MaterialTextView(context).apply {
            text = context.getString(R.string.report_rules_link)
            textSize = 14f
            setTextColor(resolveColor(android.R.attr.colorAccent, R.color.report_accent_fallback))
            setPadding(px(16), px(16), px(16), px(24))
            setOnClickListener {
                context.startActivity(Intent(Intent.ACTION_VIEW, "https://vk.com/rules".toUri()))
            }
        }
        list.addView(help)
        scroll.addView(list)
        contentContainer.addView(scroll)

        sendButton = MaterialButton(context).apply {
            text = context.getString(R.string.report_send)
            isAllCaps = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(px(16), px(8), px(16), px(16)) }
        }
        contentContainer.addView(sendButton)

        fun currentDetails(): String? {
            val parts = mutableListOf<String>()
            selectedOption?.let { parts.add(it) }
            val typed = commentInput.text?.toString()?.trim()
            if (!typed.isNullOrEmpty()) parts.add(typed)
            return parts.joinToString(" — ").takeIf { it.isNotEmpty() }
        }

        updateSendButton()
        commentInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) = updateSendButton()
        })
        sendButton.setOnClickListener {
            val details = currentDetails()
            dismiss()
            onSend(Result(reason.legacyReason, reason.ownerType, details))
        }
    }

    private fun questionRes(): Int = when (target) {
        Target.POST, Target.COMMENT -> R.string.report_question_material
        Target.COMMUNITY -> R.string.report_question_community
        Target.USER -> R.string.report_question_profile
    }

    private fun sectionTitle(text: String): TextView = MaterialTextView(context).apply {
        this.text = text
        textSize = 16f
        setTypeface(null, Typeface.BOLD)
        setTextColor(resolveColor(android.R.attr.textColorPrimary, R.color.report_text_fallback))
        setPadding(px(16), px(20), px(16), px(12))
    }

    private fun rowView(text: String, click: () -> Unit): TextView =
        MaterialTextView(context).apply {
            this.text = text
            textSize = 16f
            setTextColor(
                resolveColor(
                    android.R.attr.textColorPrimary,
                    R.color.report_text_fallback
                )
            )
            setPadding(px(16), px(16), px(16), px(16))
            setBackgroundResource(resolveAttrRef(android.R.attr.selectableItemBackground))
            setOnClickListener { click() }
        }

    private fun divider(): View = View(context).apply {
        setBackgroundColor(resolveColor(R.attr.dividerColor, R.color.report_muted_fallback))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            px(1)
        ).apply { setMargins(px(16), 0, px(16), 0) }
    }

    private fun resolveAttrRef(attr: Int): Int {
        val ta = context.obtainStyledAttributes(intArrayOf(attr))
        return try {
            ta.getResourceId(0, 0)
        } finally {
            ta.recycle()
        }
    }

    private fun resolveColor(attr: Int, fallback: Int): Int {
        val ta = context.obtainStyledAttributes(intArrayOf(attr))
        val color = try {
            ta.getColor(0, 0)
        } finally {
            ta.recycle()
        }
        return if (color != 0) color else ContextCompat.getColor(
            context,
            fallback
        )
    }
}
