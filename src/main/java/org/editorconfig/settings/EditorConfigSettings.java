// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.editorconfig.settings;

import consulo.language.codeStyle.CodeStyleSettings;
import consulo.language.codeStyle.CustomCodeStyleSettings;

/**
 * @author Dennis.Ushakov
 */
public class EditorConfigSettings extends CustomCodeStyleSettings {
    public boolean ENABLED = true;

    public EditorConfigSettings(CodeStyleSettings container) {
        super("editorconfig", container);
    }

    public static boolean isEnabled(CodeStyleSettings settings) {
        return settings.getCustomSettings(EditorConfigSettings.class).ENABLED;
    }

    public static void setEnabled(CodeStyleSettings settings, boolean enabled) {
        settings.getCustomSettings(EditorConfigSettings.class).ENABLED = enabled;
    }
}
