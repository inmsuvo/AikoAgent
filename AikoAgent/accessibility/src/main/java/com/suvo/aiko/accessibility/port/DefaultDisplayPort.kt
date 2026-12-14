package com.suvo.aiko.accessibility.port

import android.view.Display
import com.suvo.aiko.accessibility.driver.AccessibilityDriver
import com.suvo.aiko.accessibility.driver.SystemAccessibilityDriver
import com.suvo.aiko.accessibility.shell.ShellPointerDriver
import com.suvo.aiko.api.screen.DefaultDisplayPort as IDefaultDisplayPort

open class DefaultDisplayPort(
    driver: AccessibilityDriver = SystemAccessibilityDriver,
    shell: ShellPointerDriver = ShellPointerDriver(),
) : A11yDisplayPort(Display.DEFAULT_DISPLAY, driver, shell), IDefaultDisplayPort
