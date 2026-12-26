/*
 * Copyright 2013-2026 consulo.io
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.editorconfig.plugincomponents;

import consulo.annotation.component.ComponentScope;
import consulo.annotation.component.TopicImpl;
import consulo.language.codeStyle.CodeStyleSettingsManager;
import consulo.project.Project;
import consulo.project.ProjectManager;
import consulo.virtualFileSystem.VirtualFile;
import consulo.virtualFileSystem.event.BulkFileListenerBackgroundable;
import consulo.virtualFileSystem.event.VFileContentChangeEvent;
import consulo.virtualFileSystem.event.VFileCopyEvent;
import consulo.virtualFileSystem.event.VFileCreateEvent;
import consulo.virtualFileSystem.event.VFileDeleteEvent;
import consulo.virtualFileSystem.event.VFileEvent;
import consulo.virtualFileSystem.event.VFileMoveEvent;
import consulo.virtualFileSystem.event.VFilePropertyChangeEvent;
import jakarta.inject.Inject;

import java.util.List;

/**
 * Tells the editors and the status bar when the code style of a file may have become another one: an {@code .editorconfig} was changed,
 * or a file has got another path.
 */
@TopicImpl(ComponentScope.APPLICATION)
public class EditorConfigModificationListener implements BulkFileListenerBackgroundable {
    private final EditorConfigPropertiesService myPropertiesService;
    private final ProjectManager myProjectManager;

    @Inject
    public EditorConfigModificationListener(EditorConfigPropertiesService propertiesService, ProjectManager projectManager) {
        myPropertiesService = propertiesService;
        myProjectManager = projectManager;
    }

    @Override
    public void after(List<? extends VFileEvent> events) {
        if (events.stream().noneMatch(EditorConfigModificationListener::isRelevant)) {
            return;
        }

        myPropertiesService.clearCache();
        for (Project project : myProjectManager.getOpenProjects()) {
            project.getUIAccess().give(() -> {
                if (!project.isDisposed()) {
                    CodeStyleSettingsManager.getInstance(project).fireCodeStyleSettingsChanged(null);
                }
            });
        }
    }

    private static boolean isRelevant(VFileEvent event) {
        return switch (event) {
            case VFileMoveEvent moveEvent -> true;
            case VFilePropertyChangeEvent changeEvent -> VirtualFile.PROP_NAME.equals(changeEvent.getPropertyName());
            case VFileDeleteEvent deleteEvent -> deleteEvent.getFile().isDirectory() || isEditorConfig(deleteEvent.getFile().getName());
            case VFileCreateEvent createEvent -> isEditorConfig(createEvent.getChildName());
            case VFileCopyEvent copyEvent -> isEditorConfig(copyEvent.getNewChildName());
            case VFileContentChangeEvent contentEvent -> isEditorConfig(contentEvent.getFile().getName());
            default -> false;
        };
    }

    private static boolean isEditorConfig(String fileName) {
        return EditorConfigPropertiesService.FILE_NAME.equals(fileName);
    }
}
