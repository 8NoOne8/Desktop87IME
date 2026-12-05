package com.example.desktop87ime

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.content.res.ColorStateList
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

class MainActivity : Activity() {
    private val pageColor = Color.rgb(9, 10, 13)
    private val panelColor = Color.rgb(23, 25, 31)
    private val primaryTextColor = Color.rgb(230, 234, 240)
    private val secondaryTextColor = Color.rgb(160, 169, 182)
    private val accentColor = Color.rgb(83, 156, 235)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = pageColor
        window.navigationBarColor = pageColor
        window.decorView.systemUiVisibility = 0

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(24))
            setBackgroundColor(pageColor)
        }
        val scrollView = ScrollView(this).apply {
            isFillViewport = true
            addView(content)
        }

        val settingsButton = Button(this).apply {
            text = "System Keyboard Settings"
            isAllCaps = false
            setTextColor(primaryTextColor)
            backgroundTintList = ColorStateList.valueOf(panelColor)
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
            }
        }
        content.addView(settingsButton, matchWidth())

        addSlider(
            content,
            "Keyboard Height",
            35,
            65,
            KeyboardPrefs.heightPercent(this),
            "%",
            KeyboardPrefs::setHeightPercent
        )
        addSlider(
            content,
            "Letter Hit-Box Width",
            100,
            180,
            KeyboardPrefs.hitBoxPercent(this),
            "%",
            KeyboardPrefs::setHitBoxPercent
        )
        addSwitch(
            content,
            "Key Borders",
            KeyboardPrefs.keyBordersEnabled(this),
            KeyboardPrefs::setKeyBordersEnabled
        )
        addSwitch(
            content,
            "Keypress Haptics",
            KeyboardPrefs.hapticsEnabled(this),
            KeyboardPrefs::setHapticsEnabled
        )

        val testInput = EditText(this).apply {
            hint = "Test typing here..."
            setHintTextColor(secondaryTextColor)
            setTextColor(primaryTextColor)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            backgroundTintList = ColorStateList.valueOf(accentColor)
            minLines = 2
            gravity = Gravity.TOP or Gravity.START
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
        }
        content.addView(
            testInput,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(24)
            }
        )
        setContentView(scrollView)
    }

    private fun addSlider(
        parent: LinearLayout,
        title: String,
        minValue: Int,
        maxValue: Int,
        initialValue: Int,
        suffix: String,
        saveValue: (android.content.Context, Int) -> Unit
    ) {
        val section = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(22), 0, 0)
        }
        val valueLabel = TextView(this).apply {
            setTextColor(primaryTextColor)
            textSize = 16f
        }
        val slider = SeekBar(this).apply {
            max = maxValue - minValue
            progress = initialValue - minValue
            progressTintList = ColorStateList.valueOf(accentColor)
            thumbTintList = ColorStateList.valueOf(accentColor)
        }
        fun updateLabel(value: Int) {
            valueLabel.text = "$title: $value$suffix"
        }
        updateLabel(initialValue)
        slider.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                val value = minValue + progress
                updateLabel(value)
                saveValue(this@MainActivity, value)
            }

            override fun onStartTrackingTouch(seekBar: SeekBar) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar) = Unit
        })
        section.addView(valueLabel, matchWidth())
        section.addView(slider, matchWidth())
        parent.addView(section, matchWidth())
    }

    private fun addSwitch(
        parent: LinearLayout,
        label: String,
        initialValue: Boolean,
        saveValue: (android.content.Context, Boolean) -> Unit
    ) {
        val toggle = Switch(this).apply {
            text = label
            textSize = 16f
            setTextColor(primaryTextColor)
            isChecked = initialValue
            thumbTintList = ColorStateList.valueOf(accentColor)
            setOnCheckedChangeListener { _, checked -> saveValue(this@MainActivity, checked) }
        }
        parent.addView(
            toggle,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(18)
            }
        )
    }

    private fun matchWidth() =
        LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
