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
package org.editorconfig.configmanagement;

import consulo.annotation.component.ComponentScope;
import consulo.annotation.component.TopicImpl;
import consulo.document.Document;
import consulo.document.FileDocumentManager;
import consulo.document.event.FileDocumentManagerListener;
import consulo.editorConfig.EditorConfigNotification;
import consulo.editorConfig.localize.EditorConfigLocalize;
import consulo.fileEditor.statusBar.EditorBasedStatusBarPopup;
import consulo.localize.LocalizeValue;
import consulo.platform.LineSeparator;
import consulo.project.Project;
import consulo.project.ProjectLocator;
import consulo.project.ui.notification.NotificationService;
import consulo.project.ui.wm.StatusBar;
import consulo.project.ui.wm.WindowManager;
import consulo.virtualFileSystem.VirtualFile;
import consulo.virtualFileSystem.encoding.EncodingProjectManager;
import consulo.virtualFileSystem.util.VirtualFileUtil;
import jakarta.inject.Inject;
import org.editorconfig.plugincomponents.EditorConfigPropertiesService;
import org.jspecify.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Gives a file which is saved the line separator and the encoding of its {@code .editorconfig}.
 *
 * @author VISTALL
 * @since 2026-12-27
 */
@TopicImpl(ComponentScope.APPLICATION)
public class EditorConfigSaveListener implements FileDocumentManagerListener {
    private static final String END_OF_LINE = "end_of_line";
    private static final byte[] UTF8_BOM = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};

    private final EditorConfigPropertiesService myPropertiesService;
    private final ProjectLocator myProjectLocator;

    // told once per session, the file may be saved every few seconds
    private final Set<String> myReportedValues = ConcurrentHashMap.newKeySet();

    @Inject
    public EditorConfigSaveListener(EditorConfigPropertiesService propertiesService, ProjectLocator projectLocator) {
        myPropertiesService = propertiesService;
        myProjectLocator = projectLocator;
    }

    @Override
    public void beforeDocumentSaving(Document document) {
        VirtualFile file = FileDocumentManager.getInstance().getFile(document);
        if (file == null) {
            return;
        }
        Project project = myProjectLocator.guessProjectForFile(file);
        if (project == null) {
            return;
        }

        Map<String, String> properties = myPropertiesService.getEnabledProperties(project, file);
        applyLineSeparator(project, file, properties.get(END_OF_LINE));
        applyCharset(project, file, document, properties);
    }

    private void applyLineSeparator(Project project, VirtualFile file, @Nullable String value) {
        if (value == null) {
            return;
        }

        LineSeparator separator = switch (value.toLowerCase(Locale.ROOT)) {
            case "lf" -> LineSeparator.LF;
            case "crlf" -> LineSeparator.CRLF;
            case "cr" -> LineSeparator.CR;
            default -> null;
        };
        if (separator == null) {
            reportWrongValue(project, file, END_OF_LINE, value);
            return;
        }

        String text = separator.getSeparatorString();
        if (!text.equals(file.getDetectedLineSeparator())) {
            file.setDetectedLineSeparator(text);
            updateLineSeparatorWidget(project);
        }
    }

    private static void updateLineSeparatorWidget(Project project) {
        project.getUIAccess().give(() -> {
            StatusBar statusBar = project.isDisposed() ? null : WindowManager.getInstance().getStatusBar(project);
            if (statusBar != null) {
                statusBar.<EditorBasedStatusBarPopup>findWidget(
                    widget -> "lineSeparatorWidget".equals(widget.getId()) && widget instanceof EditorBasedStatusBarPopup
                ).ifPresent(EditorBasedStatusBarPopup::update);
            }
        });
    }

    private void applyCharset(Project project, VirtualFile file, Document document, Map<String, String> properties) {
        String value = properties.get(EditorConfigCharset.KEY);
        if (value == null) {
            return;
        }

        EditorConfigCharset charset = EditorConfigCharset.find(properties);
        if (charset == null) {
            reportWrongValue(project, file, EditorConfigCharset.KEY, value);
            return;
        }

        byte[] bom = charset.withBom() ? UTF8_BOM : null;
        // the other charsets have the mark they need, the file adds it itself
        boolean isSameMark = !StandardCharsets.UTF_8.equals(charset.charset()) || Arrays.equals(bom, file.getBOM());
        if (isSameMark && charset.charset().equals(file.getCharset())) {
            return;
        }
        if (!charset.charset().newEncoder().canEncode(document.getCharsSequence())) {
            // the characters would be lost
            report(
                project,
                file.getUrl() + EditorConfigCharset.KEY + value,
                EditorConfigLocalize.notificationCharsetNotPossible(getPresentablePath(project, file), value)
            );
            return;
        }

        file.setBOM(bom);
        EncodingProjectManager.getInstance(project).setEncodingOnSave(file, charset.charset());
    }

    private void reportWrongValue(Project project, VirtualFile file, String key, String value) {
        report(
            project,
            file.getUrl() + key + value,
            EditorConfigLocalize.notificationWrongValue(value, key, getPresentablePath(project, file))
        );
    }

    private void report(Project project, String id, LocalizeValue text) {
        if (myReportedValues.add(id)) {
            NotificationService.getInstance().newError(EditorConfigNotification.GROUP).content(text).notify(project);
        }
    }

    private static String getPresentablePath(Project project, VirtualFile file) {
        VirtualFile baseDir = project.getBaseDir();
        String path = baseDir == null ? null : VirtualFileUtil.getRelativePath(file, baseDir);
        return path == null ? file.getPresentableUrl() : path;
    }
}
