// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.editorconfig.configmanagement.extended;

import consulo.annotation.access.RequiredReadAction;
import consulo.editorConfig.icon.EditorConfigIconGroup;
import consulo.editorConfig.localize.EditorConfigLocalize;
import consulo.language.codeStyle.CommonCodeStyleSettings;
import consulo.language.codeStyle.IndentStatusBarUIContributor;
import consulo.language.psi.PsiFile;
import consulo.localize.LocalizeValue;
import consulo.project.Project;
import consulo.ui.ex.action.AnAction;
import consulo.ui.image.Image;
import consulo.virtualFileSystem.VirtualFile;
import org.editorconfig.configmanagement.EditorConfigActionUtil;

public class EditorConfigCodeStyleStatusBarUIContributor extends IndentStatusBarUIContributor {
    private final boolean myHasIndents;

    /**
     * @param hasIndents {@code false} if {@code .editorconfig} changes the code style of the file, but not its indents
     */
    public EditorConfigCodeStyleStatusBarUIContributor(CommonCodeStyleSettings.IndentOptions indentOptions, boolean hasIndents) {
        super(indentOptions);
        myHasIndents = hasIndents;
    }

    @Override
    public boolean areActionsAvailable(VirtualFile file) {
        return true;
    }

    @Override
    public AnAction[] getActions(PsiFile file) {
        return EditorConfigActionUtil.createNavigationActions(file);
    }

    @Override
    public LocalizeValue getActionGroupTitle() {
        return EditorConfigLocalize.editorconfig();
    }

    @Override
    public LocalizeValue getHint() {
        return myHasIndents ? EditorConfigLocalize.editorconfig() : LocalizeValue.empty();
    }

    @Override
    public boolean isShowFileIndentOptionsEnabled() {
        // the indents of the language have no effect on the file otherwise
        return !myHasIndents;
    }

    @Override
    @RequiredReadAction
    public LocalizeValue getStatusText(PsiFile psiFile) {
        return myHasIndents ? getIndentInfo(getIndentOptions()) : super.getStatusText(psiFile);
    }

    @Override
    public AnAction createDisableAction(Project project) {
        return EditorConfigActionUtil.createDisableAction(project);
    }

    @Override
    public AnAction createShowAllAction(Project project) {
        return EditorConfigActionUtil.createShowEditorConfigFilesAction(project);
    }

    @Override
    public Image getIcon() {
        return EditorConfigIconGroup.editorconfig();
    }
}
