package com.ahmad.lirawidget.ui

import com.ahmad.lirawidget.data.WidgetLayout

class CompactWidgetConfigActivity : WidgetConfigActivity() {
    override fun defaultWidgetLayout(): WidgetLayout = WidgetLayout.MINIMAL

    override fun allowsLayoutChoice(): Boolean = false
}
