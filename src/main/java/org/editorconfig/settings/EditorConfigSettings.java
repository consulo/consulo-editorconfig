// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.editorconfig.settings;

import consulo.editorConfig.EditorConfigLanguage;
import consulo.editorConfig.localize.EditorConfigLocalize;
import consulo.language.codeStyle.CodeStyleSettings;
import consulo.language.codeStyle.property.CodeStyleProperty;
import consulo.language.codeStyle.property.CodeStylePropertyGroup;

/**
 * @author Dennis.Ushakov
 */
public final class EditorConfigSettings {
    public static final CodeStylePropertyGroup GROUP = CodeStylePropertyGroup.create("editorconfig");

    public static final CodeStyleProperty<Boolean> ENABLED = GROUP.bool("ENABLED")
        .title(EditorConfigLocalize.settingsEnable())
        .defaultValue(true)
        .build();

    private EditorConfigSettings() {
    }

    public static boolean isEnabled(CodeStyleSettings settings) {
        return settings.getValues(EditorConfigLanguage.INSTANCE).get(ENABLED);
    }

    public static void setEnabled(CodeStyleSettings settings, boolean enabled) {
        settings.getValues(EditorConfigLanguage.INSTANCE).set(ENABLED, enabled);
    }
}
