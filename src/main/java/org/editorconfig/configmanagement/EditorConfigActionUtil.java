// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.editorconfig.configmanagement;

import consulo.editorConfig.EditorConfigNotification;
import consulo.editorConfig.localize.EditorConfigLocalize;
import consulo.fileEditor.EditorNotifications;
import consulo.fileEditor.FileEditorManager;
import consulo.language.codeStyle.CodeStyle;
import consulo.language.codeStyle.CodeStyleSettings;
import consulo.language.codeStyle.CodeStyleSettingsManager;
import consulo.language.psi.PsiFile;
import consulo.localize.LocalizeValue;
import consulo.project.Project;
import consulo.project.ui.notification.NotificationService;
import consulo.searchEverywhere.SearchEverywhereManager;
import consulo.ui.annotation.RequiredUIAccess;
import consulo.ui.ex.action.AnAction;
import consulo.ui.ex.action.DefaultActionGroup;
import consulo.ui.ex.action.DumbAwareAction;
import consulo.virtualFileSystem.VirtualFile;
import consulo.virtualFileSystem.util.VirtualFileUtil;
import org.editorconfig.plugincomponents.EditorConfigPropertiesService;
import org.editorconfig.settings.EditorConfigSettings;

import java.util.List;

public final class EditorConfigActionUtil {
    private static final String FILES_CONTRIBUTOR_ID = "FileSearchEverywhereContributor";

    private EditorConfigActionUtil() {
    }

    /**
     * @return an action which opens the {@code .editorconfig} of the file, a group of them when there are several
     */
    public static AnAction[] createNavigationActions(PsiFile file) {
        VirtualFile virtualFile = file.getVirtualFile();
        List<VirtualFile> configs = virtualFile == null
            ? List.of()
            : EditorConfigPropertiesService.getInstance().getEditorConfigs(virtualFile);
        if (configs.isEmpty()) {
            return AnAction.EMPTY_ARRAY;
        }

        Project project = file.getProject();
        if (configs.size() == 1) {
            return new AnAction[]{createOpenAction(project, configs.getFirst(), EditorConfigLocalize.actionOpenFile())};
        }

        DefaultActionGroup group = new DefaultActionGroup(EditorConfigLocalize.actionOpenFile(), true);
        for (VirtualFile config : configs) {
            group.add(createOpenAction(project, config, LocalizeValue.of(getPresentablePath(project, config))));
        }
        return new AnAction[]{group};
    }

    private static AnAction createOpenAction(Project project, VirtualFile config, LocalizeValue text) {
        return DumbAwareAction.create(text, event -> FileEditorManager.getInstance(project).openFileAsync(config, true, true));
    }

    private static String getPresentablePath(Project project, VirtualFile config) {
        VirtualFile baseDir = project.getBaseDir();
        String path = baseDir == null ? null : VirtualFileUtil.getRelativePath(config, baseDir);
        return path == null ? config.getPresentableUrl() : path;
    }

    public static AnAction createDisableAction(Project project) {
        return DumbAwareAction.create(EditorConfigLocalize.actionDisable(), event -> {
            setEditorConfigEnabled(project, false);

            NotificationService.getInstance()
                .newInfo(EditorConfigNotification.GROUP)
                .content(EditorConfigLocalize.notificationDisabled())
                .addClosingAction(EditorConfigLocalize.actionEnable(), () -> setEditorConfigEnabled(project, true))
                .notify(project);
        });
    }

    public static AnAction createShowEditorConfigFilesAction(Project project) {
        return DumbAwareAction.create(
            EditorConfigLocalize.actionShowFiles(),
            event -> SearchEverywhereManager.getInstance(project).show(FILES_CONTRIBUTOR_ID, EditorConfigPropertiesService.FILE_NAME, event)
        );
    }

    @RequiredUIAccess
    public static void setEditorConfigEnabled(Project project, boolean enabled) {
        CodeStyleSettings settings = CodeStyle.getSettings(project);
        if (EditorConfigSettings.isEnabled(settings) != enabled) {
            EditorConfigSettings.setEnabled(settings, enabled);
            CodeStyleSettingsManager.getInstance(project).notifyCodeStyleSettingsChanged();
            EditorNotifications.getInstance(project).updateAllNotifications();
        }
    }
}
