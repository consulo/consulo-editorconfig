// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.editorconfig.configmanagement.extended;

import consulo.annotation.access.RequiredReadAction;
import consulo.annotation.component.ExtensionImpl;
import consulo.application.ReadAction;
import consulo.editorConfig.localize.EditorConfigLocalize;
import consulo.language.codeStyle.CodeStyle;
import consulo.language.codeStyle.CodeStyleFileLayer;
import consulo.language.codeStyle.CodeStyleSettings;
import consulo.language.codeStyle.CodeStyleSettingsModifier;
import consulo.language.codeStyle.CodeStyleStatusBarUIContributor;
import consulo.language.psi.PsiFile;
import consulo.localize.LocalizeValue;
import consulo.module.content.ProjectRootManager;
import consulo.project.Project;
import consulo.virtualFileSystem.VirtualFile;
import jakarta.inject.Inject;
import org.editorconfig.plugincomponents.EditorConfigPropertiesService;
import org.editorconfig.settings.EditorConfigSettings;

import java.util.function.Consumer;

@ExtensionImpl
public class EditorConfigCodeStyleSettingsModifier implements CodeStyleSettingsModifier {
    private final EditorConfigPropertiesService myPropertiesService;

    @Inject
    public EditorConfigCodeStyleSettingsModifier(EditorConfigPropertiesService propertiesService) {
        myPropertiesService = propertiesService;
    }

    @Override
    @RequiredReadAction
    public void modifySettings(CodeStyleFileLayer layer, CodeStyleSettings settings, PsiFile file) {
        VirtualFile virtualFile = file.getOriginalFile().getVirtualFile();
        if (virtualFile == null || !EditorConfigSettings.isEnabled(settings)) {
            return;
        }

        layer.addDependency(myPropertiesService);
        EditorConfigCodeStyle.fill(layer, settings, file.getLanguage(), myPropertiesService.getProperties(virtualFile));
    }

    @Override
    public boolean mayOverrideSettingsOf(Project project) {
        if (!EditorConfigSettings.isEnabled(CodeStyle.getSettings(project))) {
            return false;
        }

        return ReadAction.compute(() -> {
            if (project.isDisposed()) {
                return false;
            }
            for (VirtualFile root : ProjectRootManager.getInstance(project).getContentRoots()) {
                if (!myPropertiesService.getEditorConfigs(root).isEmpty()) {
                    return true;
                }
            }
            return false;
        });
    }

    @Override
    public LocalizeValue getName() {
        return EditorConfigLocalize.editorconfig();
    }

    @Override
    @RequiredReadAction
    public CodeStyleStatusBarUIContributor getStatusBarUiContributor(CodeStyleFileLayer layer, PsiFile file) {
        return new EditorConfigCodeStyleStatusBarUIContributor(CodeStyle.getIndentOptions(file), layer.hasIndents(file.getLanguage()));
    }

    @Override
    public Consumer<CodeStyleSettings> getDisablingFunction() {
        return settings -> EditorConfigSettings.setEnabled(settings, false);
    }
}
