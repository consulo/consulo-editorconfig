// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.editorconfig.configmanagement;

import consulo.annotation.component.ExtensionImpl;
import consulo.project.Project;
import consulo.project.ProjectLocator;
import consulo.virtualFileSystem.VirtualFile;
import consulo.virtualFileSystem.encoding.Utf8BomOptionProvider;
import jakarta.inject.Inject;
import org.editorconfig.plugincomponents.EditorConfigPropertiesService;

@ExtensionImpl
public class EditorConfigUtf8BomOptionProvider implements Utf8BomOptionProvider {
    private final EditorConfigPropertiesService myPropertiesService;
    private final ProjectLocator myProjectLocator;

    @Inject
    public EditorConfigUtf8BomOptionProvider(EditorConfigPropertiesService propertiesService, ProjectLocator projectLocator) {
        myPropertiesService = propertiesService;
        myProjectLocator = projectLocator;
    }

    @Override
    public boolean shouldAddBOMForNewUtf8File(VirtualFile file) {
        Project project = myProjectLocator.guessProjectForFile(file);
        if (project == null) {
            return false;
        }

        EditorConfigCharset charset = EditorConfigCharset.find(myPropertiesService.getEnabledProperties(project, file));
        return charset != null && charset.withBom();
    }
}
