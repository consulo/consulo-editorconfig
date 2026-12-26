// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.editorconfig.configmanagement.editor;

import consulo.annotation.access.RequiredReadAction;
import consulo.annotation.component.ExtensionImpl;
import consulo.editorConfig.EditorConfigFileType;
import consulo.editorConfig.localize.EditorConfigLocalize;
import consulo.fileEditor.EditorNotificationBuilder;
import consulo.fileEditor.EditorNotificationProvider;
import consulo.fileEditor.FileEditor;
import consulo.language.codeStyle.CodeStyle;
import consulo.project.Project;
import consulo.virtualFileSystem.VirtualFile;
import jakarta.inject.Inject;
import org.editorconfig.configmanagement.EditorConfigActionUtil;
import org.editorconfig.settings.EditorConfigSettings;
import org.jspecify.annotations.Nullable;

import java.util.function.Supplier;

@ExtensionImpl
public class EditorConfigEditorNotificationProvider implements EditorNotificationProvider {
    private final Project myProject;

    @Inject
    public EditorConfigEditorNotificationProvider(Project project) {
        myProject = project;
    }

    @Override
    public String getId() {
        return "editorconfig-disabled";
    }

    @Override
    @RequiredReadAction
    public @Nullable EditorNotificationBuilder buildNotification(
        VirtualFile file,
        FileEditor fileEditor,
        Supplier<EditorNotificationBuilder> builderFactory
    ) {
        if (file.getFileType() != EditorConfigFileType.INSTANCE || EditorConfigSettings.isEnabled(CodeStyle.getSettings(myProject))) {
            return null;
        }
        return builderFactory.get()
            .asWarning()
            .withText(EditorConfigLocalize.editorNotificationDisabled())
            .withAction(EditorConfigLocalize.actionEnable(), event -> EditorConfigActionUtil.setEditorConfigEnabled(myProject, true));
    }
}
