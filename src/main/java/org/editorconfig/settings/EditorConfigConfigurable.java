// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.editorconfig.settings;

import consulo.annotation.component.ExtensionImpl;
import consulo.disposer.Disposable;
import consulo.editorConfig.localize.EditorConfigLocalize;
import consulo.language.codeStyle.CodeStyleSettings;
import consulo.language.codeStyle.ui.setting.GeneralCodeStyleOptionsProvider;
import consulo.ui.CheckBox;
import consulo.ui.Component;
import consulo.ui.Label;
import consulo.ui.annotation.RequiredUIAccess;
import consulo.ui.layout.DockLayout;
import consulo.ui.layout.LabeledLayout;
import consulo.ui.style.ComponentColors;
import org.jspecify.annotations.Nullable;

/**
 * @author Dennis.Ushakov
 */
@ExtensionImpl
public class EditorConfigConfigurable implements GeneralCodeStyleOptionsProvider {
    private @Nullable CheckBox myEnabled;

    @Override
    @RequiredUIAccess
    public Component createUIComponent(Disposable parentDisposable) {
        CheckBox enabled = CheckBox.create(EditorConfigSettings.ENABLED.getTitle());
        myEnabled = enabled;

        Label note = Label.create(EditorConfigLocalize.settingsNote());
        note.setForegroundColor(ComponentColors.DISABLED_TEXT);

        return LabeledLayout.create(EditorConfigLocalize.editorconfig(), DockLayout.create().left(enabled).right(note));
    }

    @Override
    public boolean isModified(CodeStyleSettings settings) {
        CheckBox enabled = myEnabled;
        return enabled != null && enabled.getValueOrError() != EditorConfigSettings.isEnabled(settings);
    }

    @Override
    public void apply(CodeStyleSettings settings) {
        CheckBox enabled = myEnabled;
        if (enabled != null) {
            EditorConfigSettings.setEnabled(settings, enabled.getValueOrError());
        }
    }

    @Override
    @RequiredUIAccess
    public void reset(CodeStyleSettings settings) {
        CheckBox enabled = myEnabled;
        if (enabled != null) {
            enabled.setValue(EditorConfigSettings.isEnabled(settings));
        }
    }

    @Override
    @RequiredUIAccess
    public void disposeUIResources() {
        myEnabled = null;
    }

    @Override
    @RequiredUIAccess
    public boolean isModified() {
        return false;
    }

    @Override
    @RequiredUIAccess
    public void apply() {
    }

    @Override
    @RequiredUIAccess
    public void reset() {
    }
}
