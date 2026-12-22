package com.altomedia.magicnotes

import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.altomedia.magicnotes.databinding.ActivityTutorialBinding
import com.altomedia.magicnotes.util.applyEdgeToEdge
import com.google.android.material.card.MaterialCardView
import java.util.Locale
import kotlin.math.roundToInt

class TutorialActivity : AppCompatActivity() {
    private lateinit var binding: ActivityTutorialBinding

    private data class Step(val title: String, val body: String)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTutorialBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applyEdgeToEdge(binding.root)

        binding.btnTutorialBack.setOnClickListener { finish() }
        renderTutorial()
    }

    private fun renderTutorial() {
        val intro = TextView(this).apply {
            text = getString(R.string.tutorial_intro)
            setTextColor(ContextCompat.getColor(this@TutorialActivity, R.color.magicnote_muted))
            textSize = 15f
            setLineSpacing(dp(4).toFloat(), 1f)
        }
        binding.tutorialContent.addView(
            intro,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(16) }
        )

        val steps = listOf(
            Step(
                getString(R.string.tutorial_step_create_title),
                getString(R.string.tutorial_step_create_body)
            ),
            Step(
                getString(R.string.tutorial_step_write_title),
                getString(R.string.tutorial_step_write_body)
            ),
            Step(
                getString(R.string.tutorial_step_format_title),
                getString(R.string.tutorial_step_format_body)
            ),
            Step(
                getString(R.string.tutorial_step_link_title),
                getString(R.string.tutorial_step_link_body)
            ),
            Step(
                getString(R.string.tutorial_step_image_title),
                getString(R.string.tutorial_step_image_body)
            ),
            Step(
                getString(R.string.tutorial_step_tools_title),
                getString(R.string.tutorial_step_tools_body)
            ),
            Step(
                getString(R.string.tutorial_step_organize_title),
                getString(R.string.tutorial_step_organize_body)
            ),
            Step(
                getString(R.string.tutorial_step_find_title),
                getString(R.string.tutorial_step_find_body)
            ),
            Step(
                getString(R.string.tutorial_step_export_title),
                getString(R.string.tutorial_step_export_body)
            ),
            Step(
                getString(R.string.tutorial_step_backup_title),
                getString(R.string.tutorial_step_backup_body)
            ),
            Step(
                getString(R.string.tutorial_step_alto_title),
                getString(R.string.tutorial_step_alto_body)
            ),
            Step(
                getString(R.string.tutorial_step_security_title),
                getString(R.string.tutorial_step_security_body)
            )
        )

        steps.forEachIndexed { index, step ->
            binding.tutorialContent.addView(createStep(index + 1, step))
        }

        val footer = TextView(this).apply {
            text = getString(R.string.tutorial_footer)
            setTextColor(ContextCompat.getColor(this@TutorialActivity, R.color.magicnote_muted))
            textSize = 13f
            setLineSpacing(dp(3).toFloat(), 1f)
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, 0)
        }
        binding.tutorialContent.addView(
            footer,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
    }

    private fun createStep(number: Int, step: Step): View {
        val card = MaterialCardView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
            radius = dp(18).toFloat()
            cardElevation = 0f
            strokeWidth = dp(1)
            strokeColor = ContextCompat.getColor(this@TutorialActivity, R.color.magicnote_line)
            setCardBackgroundColor(
                ContextCompat.getColor(this@TutorialActivity, R.color.magicnote_surface)
            )
            setContentPadding(dp(16), dp(16), dp(16), dp(16))
        }

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.TOP
        }
        val badge = TextView(this).apply {
            text = String.format(Locale.getDefault(), "%d", number)
            gravity = Gravity.CENTER
            setTextColor(ContextCompat.getColor(this@TutorialActivity, R.color.magicnote_purple))
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            background = ContextCompat.getDrawable(
                this@TutorialActivity,
                R.drawable.bg_tutorial_step
            )
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply {
                marginEnd = dp(12)
            }
        }
        val textColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        val title = TextView(this).apply {
            text = step.title
            setTextColor(ContextCompat.getColor(this@TutorialActivity, R.color.magicnote_ink))
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
        }
        val body = TextView(this).apply {
            text = step.body
            setTextColor(ContextCompat.getColor(this@TutorialActivity, R.color.magicnote_muted))
            textSize = 14f
            setLineSpacing(dp(3).toFloat(), 1f)
            setPadding(0, dp(5), 0, 0)
        }
        textColumn.addView(title)
        textColumn.addView(body)
        row.addView(badge)
        row.addView(
            textColumn,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        card.addView(row)
        return card
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).roundToInt()
}
