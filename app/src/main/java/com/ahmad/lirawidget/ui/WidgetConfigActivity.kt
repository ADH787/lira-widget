package com.ahmad.lirawidget.ui

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.os.Handler

import android.os.Looper
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.ahmad.lirawidget.R
import com.ahmad.lirawidget.data.AccentColor
import com.ahmad.lirawidget.data.ApiClient
import com.ahmad.lirawidget.data.City
import com.ahmad.lirawidget.data.LiraUnit
import com.ahmad.lirawidget.data.MarketData
import com.ahmad.lirawidget.data.RateDirection
import com.ahmad.lirawidget.data.RateRepository
import com.ahmad.lirawidget.data.RateType
import com.ahmad.lirawidget.data.WidgetConfig
import com.ahmad.lirawidget.data.WidgetConfigStore
import com.ahmad.lirawidget.data.WidgetLayout
import com.ahmad.lirawidget.data.WidgetTheme
import com.ahmad.lirawidget.util.RateFormatter
import com.ahmad.lirawidget.widget.WidgetRenderer
import com.ahmad.lirawidget.widget.WidgetScheduler
import java.util.concurrent.Executors

open class WidgetConfigActivity : Activity() {

    private var appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID
    private var market: MarketData? = null
    private var cityOptions: List<City> = emptyList()
    private var selectedCitySlug: String = "damascus"
    private var networkLoading = false
    private var networkFailed = false
    private var ignoringSpinner = false

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    private lateinit var previewSurface: LinearLayout
    private lateinit var previewPair: TextView
    private lateinit var previewBadge: TextView
    private lateinit var previewBase: TextView
    private lateinit var previewValue: TextView
    private lateinit var previewUnit: TextView
    private lateinit var previewCity: TextView
    private lateinit var previewLive: TextView
    private lateinit var previewDot: TextView
    private lateinit var previewChangeText: TextView
    private lateinit var previewReverse: TextView
    private lateinit var previewUpdated: TextView
    private lateinit var previewBuyCard: LinearLayout
    private lateinit var previewBuyLabel: TextView
    private lateinit var previewBuyValue: TextView
    private lateinit var previewSellCard: LinearLayout
    private lateinit var previewSellLabel: TextView
    private lateinit var previewSellValue: TextView
    private lateinit var previewQuotesRow: LinearLayout
    private lateinit var previewMinimalSurface: LinearLayout
    private lateinit var previewMinimalPair: TextView
    private lateinit var previewMinimalValue: TextView
    private lateinit var previewMinimalUnit: TextView
    private lateinit var retryButton: TextView

    private lateinit var rateGroup: RadioGroup
    private lateinit var directionGroup: RadioGroup
    private lateinit var unitGroup: RadioGroup
    private lateinit var layoutGroup: RadioGroup
    private lateinit var themeGroup: RadioGroup
    private lateinit var accentGroup: RadioGroup
    private lateinit var citySpinner: Spinner
    private lateinit var intervalSpinner: Spinner
    private lateinit var showChangeSwitch: Switch
    private lateinit var showReverseSwitch: Switch
    private lateinit var showBuySellSwitch: Switch
    private lateinit var saveButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        setContentView(R.layout.activity_widget_config)
        setResult(Activity.RESULT_CANCELED)

        appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        )
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        bindViews()
        applyInsets()
        if (!allowsLayoutChoice()) {
            findViewById<View>(R.id.layout_label).visibility = View.GONE
            findViewById<View>(R.id.layout_group).visibility = View.GONE
            findViewById<View>(R.id.layout_hint).visibility = View.GONE
            findViewById<View>(R.id.layout_divider).visibility = View.GONE
        }
        wireActions()

        val existing = WidgetConfigStore.exists(this, appWidgetId)
        val addTitle = if (defaultWidgetLayout() == WidgetLayout.MINIMAL) {
            R.string.config_new_compact
        } else {
            R.string.config_new
        }
        findViewById<TextView>(R.id.config_title).setText(
            if (existing) R.string.config_existing else addTitle,
        )

        val savedConfig = WidgetConfigStore.load(this, appWidgetId)
        val config = if (existing) {
            savedConfig
        } else {
            savedConfig.copy(layout = defaultWidgetLayout())
        }
        market = RateRepository.cached(this)
        selectedCitySlug = config.citySlug
        populateCities()
        populateIntervals(config.refreshMinutes)
        applyConfigToControls(config)
        updatePreview()

        loadRates()
    }

    private fun bindViews() {
        previewSurface = findViewById(R.id.preview_surface)
        previewPair = findViewById(R.id.preview_pair)
        previewBadge = findViewById(R.id.preview_badge)
        previewBase = findViewById(R.id.preview_base)
        previewValue = findViewById(R.id.preview_value)
        previewUnit = findViewById(R.id.preview_unit)
        previewCity = findViewById(R.id.preview_city)
        previewLive = findViewById(R.id.preview_live)
        previewDot = findViewById(R.id.preview_dot)
        previewChangeText = findViewById(R.id.preview_change_text)
        previewReverse = findViewById(R.id.preview_reverse)
        previewUpdated = findViewById(R.id.preview_updated)
        previewBuyCard = findViewById(R.id.preview_buy_card)
        previewBuyLabel = findViewById(R.id.preview_buy_label)
        previewBuyValue = findViewById(R.id.preview_buy_value)
        previewSellCard = findViewById(R.id.preview_sell_card)
        previewSellLabel = findViewById(R.id.preview_sell_label)
        previewSellValue = findViewById(R.id.preview_sell_value)
        previewQuotesRow = findViewById(R.id.preview_quotes_row)
        previewMinimalSurface = findViewById(R.id.preview_minimal_surface)
        previewMinimalPair = findViewById(R.id.preview_minimal_pair)
        previewMinimalValue = findViewById(R.id.preview_minimal_value)
        previewMinimalUnit = findViewById(R.id.preview_minimal_unit)
        retryButton = findViewById(R.id.preview_retry_button)

        rateGroup = findViewById(R.id.rate_type_group)
        directionGroup = findViewById(R.id.direction_group)
        unitGroup = findViewById(R.id.unit_group)
        layoutGroup = findViewById(R.id.layout_group)
        themeGroup = findViewById(R.id.theme_group)
        accentGroup = findViewById(R.id.accent_group)
        citySpinner = findViewById(R.id.city_spinner)
        intervalSpinner = findViewById(R.id.interval_spinner)
        showChangeSwitch = findViewById(R.id.show_change_switch)
        showReverseSwitch = findViewById(R.id.show_reverse_switch)
        showBuySellSwitch = findViewById(R.id.show_buy_sell_switch)
        saveButton = findViewById(R.id.save_button)
    }

    private fun applyInsets() {
        val root = findViewById<View>(R.id.config_root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(root)
    }

    private fun wireActions() {
        findViewById<ImageButton>(R.id.close_button).setOnClickListener { finish() }
        retryButton.setOnClickListener { loadRates() }
        saveButton.setOnClickListener { save() }

        rateGroup.setOnCheckedChangeListener { _, _ -> updatePreview() }
        directionGroup.setOnCheckedChangeListener { _, _ -> updatePreview() }
        unitGroup.setOnCheckedChangeListener { _, _ -> updatePreview() }
        layoutGroup.setOnCheckedChangeListener { _, _ -> updatePreview() }
        themeGroup.setOnCheckedChangeListener { _, _ -> updatePreview() }
        accentGroup.setOnCheckedChangeListener { _, _ -> updatePreview() }
        showChangeSwitch.setOnCheckedChangeListener { _, _ -> updatePreview() }
        showReverseSwitch.setOnCheckedChangeListener { _, _ -> updatePreview() }
        showBuySellSwitch.setOnCheckedChangeListener { _, _ -> updatePreview() }

        citySpinner.onItemSelectedListener = SimpleItemSelectedListener { position ->
            if (!ignoringSpinner) {
                cityOptions.getOrNull(position)?.let {
                    selectedCitySlug = it.slug
                    updatePreview()
                }
            }
        }
    }

    private fun applyConfigToControls(config: WidgetConfig) {
        rateGroup.check(
            when (config.rateType) {
                RateType.BUY -> R.id.rate_buy
                RateType.SELL -> R.id.rate_sell
                RateType.MID -> R.id.rate_mid
            },
        )
        directionGroup.check(
            if (config.direction == RateDirection.USD_TO_SYP) {
                R.id.direction_usd_syp
            } else {
                R.id.direction_syp_usd
            },
        )
        unitGroup.check(if (config.liraUnit == LiraUnit.NEW) R.id.unit_new else R.id.unit_old)
        layoutGroup.check(
            if (config.layout == WidgetLayout.MINIMAL) R.id.layout_minimal else R.id.layout_detailed,
        )
        themeGroup.check(
            when (config.theme) {
                WidgetTheme.SYSTEM -> R.id.theme_system
                WidgetTheme.DARK -> R.id.theme_dark
                WidgetTheme.LIGHT -> R.id.theme_light
                WidgetTheme.TRANSPARENT -> R.id.theme_transparent
            },
        )
        accentGroup.check(
            when (config.accent) {
                AccentColor.LAVENDER -> R.id.accent_lavender
                AccentColor.GOLD -> R.id.accent_gold
                AccentColor.SKY -> R.id.accent_sky
            },
        )
        showChangeSwitch.isChecked = config.showChange
        showReverseSwitch.isChecked = config.showReverse
        showBuySellSwitch.isChecked = config.showBuySell
    }

    private fun populateCities() {
        val cities = market?.cities?.takeIf { it.isNotEmpty() } ?: fallbackCities()
        cityOptions = cities
        var index = cities.indexOfFirst { it.slug == selectedCitySlug }
        if (index < 0) index = 0
        selectedCitySlug = cities[index].slug
        previewCity.text = RateFormatter.cityName(
            this,
            cities[index].nameEn,
            cities[index].nameAr,
        )

        val labels = cities.map { RateFormatter.cityName(this, it.nameEn, it.nameAr) }
        val adapter = ArrayAdapter(this, R.layout.item_spinner, labels).apply {
            setDropDownViewResource(R.layout.item_spinner_dropdown)
        }
        ignoringSpinner = true
        citySpinner.adapter = adapter
        citySpinner.setSelection(index, false)
        ignoringSpinner = false
    }

    private fun populateIntervals(selected: Int) {
        val labels = WidgetConfig.REFRESH_OPTIONS.map { intervalLabel(it) }
        val adapter = ArrayAdapter(this, R.layout.item_spinner, labels).apply {
            setDropDownViewResource(R.layout.item_spinner_dropdown)
        }
        ignoringSpinner = true
        intervalSpinner.adapter = adapter
        val index = WidgetConfig.REFRESH_OPTIONS.indexOf(selected)
            .takeIf { it >= 0 } ?: WidgetConfig.REFRESH_OPTIONS.indexOf(30)
        intervalSpinner.setSelection(index, false)
        ignoringSpinner = false
    }

    private fun intervalLabel(minutes: Int): String = when (minutes) {
        15 -> getString(R.string.interval_15)
        30 -> getString(R.string.interval_30)
        60 -> getString(R.string.interval_60)
        180 -> getString(R.string.interval_180)
        360 -> getString(R.string.interval_360)
        else -> getString(R.string.interval_manual)
    }

    private fun loadRates() {
        if (networkLoading) return
        networkLoading = true
        networkFailed = false
        updatePreview()

        executor.execute {
            val result = runCatching {
                val raw = ApiClient.fetchLatest()
                RateRepository.save(applicationContext, raw)
            }
            result.exceptionOrNull()?.let {
                RateRepository.markRefreshFailure(applicationContext)
            }
            mainHandler.post {
                if (isFinishing || isDestroyed) return@post
                networkLoading = false
                result.onSuccess {
                    market = it
                    populateCities()
                }.onFailure {
                    networkFailed = true
                }
                updatePreview()
            }
        }
    }

    private fun save() {
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
        val config = collectConfig()
        WidgetConfigStore.save(this, config)
        WidgetRenderer.update(this, appWidgetId, refreshing = true)
        WidgetScheduler.sync(this)
        WidgetScheduler.refreshNow(this)

        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        setResult(Activity.RESULT_OK, result)
        finish()
    }

    private fun collectConfig(): WidgetConfig {
        val rateType = when (rateGroup.checkedRadioButtonId) {
            R.id.rate_buy -> RateType.BUY
            R.id.rate_mid -> RateType.MID
            else -> RateType.SELL
        }
        val direction = if (directionGroup.checkedRadioButtonId == R.id.direction_syp_usd) {
            RateDirection.SYP_TO_USD
        } else {
            RateDirection.USD_TO_SYP
        }
        val unit = if (unitGroup.checkedRadioButtonId == R.id.unit_old) LiraUnit.OLD else LiraUnit.NEW
        val theme = when (themeGroup.checkedRadioButtonId) {
            R.id.theme_dark -> WidgetTheme.DARK
            R.id.theme_light -> WidgetTheme.LIGHT
            R.id.theme_transparent -> WidgetTheme.TRANSPARENT
            else -> WidgetTheme.SYSTEM
        }
        val accent = when (accentGroup.checkedRadioButtonId) {
            R.id.accent_gold -> AccentColor.GOLD
            R.id.accent_sky -> AccentColor.SKY
            else -> AccentColor.LAVENDER
        }
        val layout = if (!allowsLayoutChoice() || layoutGroup.checkedRadioButtonId == R.id.layout_minimal) {
            WidgetLayout.MINIMAL
        } else {
            WidgetLayout.DETAILED
        }
        val city = cityOptions.getOrNull(citySpinner.selectedItemPosition)?.slug
            ?: selectedCitySlug
        val refresh = WidgetConfig.REFRESH_OPTIONS.getOrNull(intervalSpinner.selectedItemPosition)
            ?: WidgetConfig.DEFAULT_REFRESH_MINUTES

        return WidgetConfig(
            appWidgetId = appWidgetId,
            citySlug = city,
            rateType = rateType,
            direction = direction,
            liraUnit = unit,
            theme = theme,
            accent = accent,
            layout = layout,
            showChange = showChangeSwitch.isChecked,
            showReverse = showReverseSwitch.isChecked,
            showBuySell = showBuySellSwitch.isChecked,
            refreshMinutes = refresh,
        )
    }

    private fun updatePreview() {
        if (!::previewSurface.isInitialized) return
        val config = collectConfig()
        val palette = WidgetStyle.palette(this, config.theme, config.accent)
        val city = market?.city(selectedCitySlug) ?: market?.fallbackCity()
        val quote = market?.quote(selectedCitySlug)
        val cityName = city?.let { RateFormatter.cityName(this, it.nameEn, it.nameAr) }
            ?: cityOptions.firstOrNull { it.slug == selectedCitySlug }?.let {
                RateFormatter.cityName(this, it.nameEn, it.nameAr)
            }
            ?: getString(R.string.city_general)

        if (config.layout == WidgetLayout.MINIMAL) {
            previewSurface.visibility = View.GONE
            previewMinimalSurface.visibility = View.VISIBLE
            previewMinimalSurface.setBackgroundResource(palette.rootBackground)
            previewMinimalPair.setText(
                if (config.direction == RateDirection.USD_TO_SYP) {
                    R.string.widget_pair_compact
                } else {
                    R.string.widget_pair_reverse_compact
                },
            )
            previewMinimalPair.setTextColor(palette.secondary)
            val value = quote?.let { RateFormatter.formatMainValue(it, config) } ?: "—"
            previewMinimalValue.setTextSize(if (value.length >= 8) 40f else 54f)
            previewMinimalValue.setTextColor(palette.primary)
            previewMinimalUnit.setTextColor(palette.secondary)
            previewMinimalValue.text = value
            previewMinimalUnit.text = RateFormatter.unitSuffix(this, config)
            retryButton.visibility = if (networkFailed && !networkLoading) View.VISIBLE else View.GONE
            return
        }

        previewSurface.visibility = View.VISIBLE
        previewMinimalSurface.visibility = View.GONE
        previewSurface.setBackgroundResource(palette.rootBackground)
        previewBadge.setBackgroundResource(palette.selectedBackground)
        previewBadge.setTextColor(palette.onAccent)
        previewPair.setTextColor(palette.secondary)
        previewCity.setTextColor(palette.secondary)
        previewBase.setTextColor(palette.secondary)
        previewValue.setTextColor(palette.primary)
        previewUnit.setTextColor(palette.secondary)
        previewReverse.setTextColor(palette.secondary)
        previewUpdated.setTextColor(palette.secondary)

        previewPair.setText(
            if (config.direction == RateDirection.USD_TO_SYP) {
                R.string.widget_pair
            } else {
                R.string.widget_pair_reverse
            },
        )
        previewCity.text = cityName
        previewBadge.text = RateFormatter.rateTypeLabel(this, config.rateType, uppercase = true)
        previewBase.text = getString(
            when {
                config.direction == RateDirection.USD_TO_SYP -> R.string.one_usd
                config.liraUnit == LiraUnit.OLD -> R.string.one_old_syp
                else -> R.string.one_new_syp
            },
        )
        previewUnit.text = RateFormatter.unitSuffix(this, config)
        previewValue.text = quote?.let { RateFormatter.formatMainValue(it, config) } ?: "—"

        previewQuotesRow.visibility = if (config.showBuySell) View.VISIBLE else View.GONE
        previewBuyLabel.setTextColor(palette.secondary)
        previewBuyValue.setTextColor(palette.primary)
        previewSellLabel.setTextColor(palette.secondary)
        previewSellValue.setTextColor(palette.primary)
        previewBuyCard.setBackgroundResource(palette.surfaceBackground)
        previewSellCard.setBackgroundResource(palette.surfaceBackground)
        if (config.rateType == RateType.BUY) {
            previewBuyCard.setBackgroundResource(palette.selectedBackground)
            previewBuyLabel.setTextColor(palette.onAccent)
            previewBuyValue.setTextColor(palette.onAccent)
        } else if (config.rateType == RateType.SELL) {
            previewSellCard.setBackgroundResource(palette.selectedBackground)
            previewSellLabel.setTextColor(palette.onAccent)
            previewSellValue.setTextColor(palette.onAccent)
        }
        previewBuyValue.text = quote?.let { RateFormatter.formatSyp(it.buy, config.liraUnit) } ?: "—"
        previewSellValue.text = quote?.let { RateFormatter.formatSyp(it.sell, config.liraUnit) } ?: "—"

        previewChangeText.visibility = if (config.showChange && quote != null) View.VISIBLE else View.GONE
        if (quote != null) {
            previewChangeText.text = getString(
                R.string.change_today,
                RateFormatter.formatPercent(quote.change),
            )
            previewChangeText.setTextColor(
                when {
                    quote.change > 0.0001 -> palette.positive
                    quote.change < -0.0001 -> palette.negative
                    else -> palette.neutral
                },
            )
        }

        previewReverse.visibility = if (config.showReverse && quote != null) View.VISIBLE else View.GONE
        if (quote != null) {
            previewReverse.text = RateFormatter.reverseConversion(this, config, quote)
        }

        if (networkLoading) {
            previewDot.setTextColor(palette.secondary)
            previewLive.setText(R.string.widget_loading)
            previewLive.setTextColor(palette.secondary)
            previewUpdated.setText(R.string.updating_rates)
            previewUpdated.setTextColor(palette.secondary)
        } else if (networkFailed || RateRepository.lastRefreshFailed(this)) {
            previewDot.setTextColor(palette.warning)
            previewLive.setText(R.string.widget_cached)
            previewLive.setTextColor(palette.warning)
            previewUpdated.setText(
                if (market != null) {
                    getString(R.string.offline, RateFormatter.timeLabel(this, market!!))
                } else {
                    getString(R.string.rates_unavailable)
                },
            )
            previewUpdated.setTextColor(palette.warning)
        } else {
            previewDot.setTextColor(palette.accent)
            previewLive.setText(R.string.widget_live)
            previewLive.setTextColor(palette.accent)
            previewUpdated.text = RateFormatter.updatedLabel(this, market)
            previewUpdated.setTextColor(palette.secondary)
        }

        retryButton.visibility = if (networkFailed && !networkLoading) View.VISIBLE else View.GONE
    }

    protected open fun defaultWidgetLayout(): WidgetLayout = WidgetLayout.DETAILED

    protected open fun allowsLayoutChoice(): Boolean = true

    private fun fallbackCities(): List<City> = listOf(
        City("damascus", getString(R.string.city_general), getString(R.string.city_general)),
        City("alhasakah", getString(R.string.city_hasakah), getString(R.string.city_hasakah)),
    )

    override fun onRestoreInstanceState(savedInstanceState: Bundle) {
        super.onRestoreInstanceState(savedInstanceState)
        if (::previewSurface.isInitialized) updatePreview()
    }

    override fun onDestroy() {
        executor.shutdownNow()
        super.onDestroy()
    }

    private class SimpleItemSelectedListener(
        private val onSelected: (Int) -> Unit,
    ) : android.widget.AdapterView.OnItemSelectedListener {
        override fun onItemSelected(
            parent: android.widget.AdapterView<*>?,
            view: View?,
            position: Int,
            id: Long,
        ) {
            onSelected(position)
        }

        override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
    }
}
