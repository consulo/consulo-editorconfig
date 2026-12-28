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
package org.editorconfig;

import consulo.application.ReadAction;
import consulo.application.WriteAction;
import consulo.application.internal.TransferredWriteActionService;
import consulo.document.Document;
import consulo.document.FileDocumentManager;
import consulo.it.CodeInsightTestFixture;
import consulo.it.HeadlessProjectExtension;
import consulo.language.codeStyle.CodeStyle;
import consulo.language.codeStyle.CodeStyleConstraints;
import consulo.language.codeStyle.CodeStyleFileLayer;
import consulo.language.codeStyle.CodeStyleSettings;
import consulo.language.codeStyle.CodeStyleStatusBarUIContributor;
import consulo.language.codeStyle.CommonCodeStyleSettings;
import consulo.language.codeStyle.IndentStatusBarUIContributor;
import consulo.language.codeStyle.WrapType;
import consulo.language.codeStyle.internal.state.CodeStyleSchemeState;
import consulo.language.codeStyle.internal.state.CodeStyleXml;
import consulo.language.codeStyle.property.CodeStyleValues;
import consulo.language.codeStyle.property.StandardCodeStyle;
import consulo.language.psi.PsiDocumentManager;
import consulo.language.psi.PsiFile;
import consulo.project.Project;
import consulo.sandboxPlugin.lang.SandLanguage;
import consulo.sandboxPlugin.lang.codeStyle.SandCodeStyle;
import consulo.undoRedo.CommandProcessor;
import consulo.util.jdom.JDOMUtil;
import consulo.virtualFileSystem.VirtualFile;
import org.editorconfig.settings.EditorConfigSettings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.StringReader;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What an {@code .editorconfig} does to the files around it.
 *
 * @author VISTALL
 * @since 2026-12-27
 */
@ExtendWith(HeadlessProjectExtension.class)
public class EditorConfigTest {
    private final String myDir = "src/ec" + System.nanoTime() + "/";

    @Test
    public void generalProperties(CodeInsightTestFixture fixture) throws Exception {
        addConfig(fixture, "", """
            root = true
            [*.sand]
            indent_size = 3
            Max_Line_Length = 77
            """);
        CodeStyleSettings settings = getSettings(addFile(fixture, "a.sand", ""));
        CodeStyleValues values = settings.getValues(SandLanguage.INSTANCE);
        assertThat(values.get(StandardCodeStyle.INDENT_SIZE)).isEqualTo(3);
        assertThat(values.getSource(StandardCodeStyle.INDENT_SIZE)).isEqualTo(CodeStyleValues.Source.FILE);
        assertThat(values.get(StandardCodeStyle.TAB_SIZE)).as("the same as the indent").isEqualTo(3);
        assertThat(values.get(StandardCodeStyle.CONTINUATION_INDENT_SIZE)).as("the same as the indent").isEqualTo(3);
        assertThat(values.get(StandardCodeStyle.USE_TAB_CHARACTER)).as("not told").isFalse();
        assertThat(settings.getRightMargin(SandLanguage.INSTANCE)).isEqualTo(77);

        assertThat(getSettings(addFile(fixture, "a.txt", ""))).as("the pattern does not match")
            .isSameAs(CodeStyle.getSettings(fixture.getProject()));
    }

    @Test
    public void fileWithoutLanguageSettings(CodeInsightTestFixture fixture) throws Exception {
        addConfig(fixture, "", "root = true\n[*]\nindent_size = 3\nmax_line_length = off\n");
        PsiFile file = addFile(fixture, "a.txt", "");
        assertThat(getIndents(file).INDENT_SIZE).isEqualTo(3);
        assertThat(getSettings(file).getRightMargin(ReadAction.compute(file::getLanguage))).isEqualTo(CodeStyleConstraints.MAX_RIGHT_MARGIN);
    }

    @Test
    public void nearestFileWins(CodeInsightTestFixture fixture) throws Exception {
        addConfig(fixture, "", "root = true\n[*]\nindent_size = 3\nmax_line_length = 77\nindent_style = tab\n");
        addConfig(fixture, "in/", "[*.sand]\nindent_size = 5\nindent_style = space\nmax_line_length = unset\n");
        addConfig(fixture, "in/own/", "root = true\n[*]\nmax_line_length = 60\n");

        CodeStyleSettings settings = getSettings(addFile(fixture, "in/a.sand", ""));
        assertThat(settings.getLanguageIndentOptions(SandLanguage.INSTANCE).INDENT_SIZE).isEqualTo(5);
        assertThat(settings.getLanguageIndentOptions(SandLanguage.INSTANCE).USE_TAB_CHARACTER).isFalse();
        assertThat(settings.getRightMargin(SandLanguage.INSTANCE)).as("unset").isEqualTo(120);

        settings = getSettings(addFile(fixture, "in/own/a.sand", ""));
        assertThat(settings.getLanguageIndentOptions(SandLanguage.INSTANCE).INDENT_SIZE).as("not asked above the root").isEqualTo(4);
        assertThat(settings.getRightMargin(SandLanguage.INSTANCE)).isEqualTo(60);
    }

    @Test
    public void propertiesOfLanguages(CodeInsightTestFixture fixture) throws Exception {
        addConfig(fixture, "", """
            root = true
            [*]
            indent_size = 3
            ij_any_space_before_colon = false
            ij_spaces_within_braces = false
            ij_sand_indent_size = 7
            ij_sand_spaces_within_braces = true
            ij_sand_strings_wrap = split_into_lines
            ij_sand_no_such_option = true
            ij_other_indent_size = 1
            """);
        CodeStyleSettings settings = getSettings(addFile(fixture, "a.sand", ""));
        CodeStyleValues values = settings.getValues(SandLanguage.INSTANCE);
        assertThat(values.get(StandardCodeStyle.INDENT_SIZE)).as("the one of the language").isEqualTo(7);
        assertThat(values.get(StandardCodeStyle.SPACE_WITHIN_BRACES)).as("the one of the language").isTrue();
        assertThat(values.get(StandardCodeStyle.SPACE_BEFORE_COLON)).isFalse();
        assertThat(values.get(SandCodeStyle.STRINGS_WRAP)).isEqualTo(WrapType.ALWAYS);
        assertThat(settings.getCommonSettings(SandLanguage.INSTANCE).SPACE_BEFORE_COLON).as("reaches the formatter").isFalse();
        assertThat(getIndents(addFile(fixture, "a.txt", "")).INDENT_SIZE).isEqualTo(3);
    }

    /**
     * Written by an export of IntelliJ IDEA.
     */
    @Test
    public void namesOfIntellijIdea(CodeInsightTestFixture fixture) throws Exception {
        addConfig(fixture, "", """
            root = true
            [*]
            ij_visual_guides = 80, 40
            ij_formatter_tags_enabled = true
            ij_formatter_off_tag = @off
            ij_sand_visual_guides = 30
            ij_sand_class_brace_style = whitesmiths
            ij_sand_space_before_class_left_brace = False
            ij_sand_keep_blank_lines_before_right_brace = 7
            ij_any_block_brace_style = next_line
            [skip*]
            ij_formatter_enabled = false
            [none*]
            ij_visual_guides = none
            """);
        CodeStyleSettings settings = getSettings(addFile(fixture, "a.sand", ""));
        CommonCodeStyleSettings common = settings.getCommonSettings(SandLanguage.INSTANCE);
        assertThat(settings.getDefaultSoftMargins()).containsExactly(40, 80);
        assertThat(settings.getSoftMargins(SandLanguage.INSTANCE)).containsExactly(30);
        assertThat(settings.FORMATTER_TAGS_ENABLED).isTrue();
        assertThat(settings.FORMATTER_OFF_TAG).isEqualTo("@off");
        assertThat(settings.FORMATTER_ON_TAG).as("not told").isEqualTo("@formatter:on");
        assertThat(common.CLASS_BRACE_STYLE).isEqualTo(CommonCodeStyleSettings.NEXT_LINE_SHIFTED);
        assertThat(common.SPACE_BEFORE_CLASS_LBRACE).isFalse();
        assertThat(common.KEEP_BLANK_LINES_BEFORE_RBRACE).isEqualTo(7);
        assertThat(common.BRACE_STYLE).isEqualTo(CommonCodeStyleSettings.NEXT_LINE);

        PsiFile skipped = addFile(fixture, "skip.sand", "");
        boolean excluded = ReadAction.compute(() -> CodeStyle.getSettings(skipped).getExcludedFiles().contains(skipped));
        assertThat(excluded).isTrue();
        assertThat(getSettings(addFile(fixture, "none.sand", "")).getDefaultSoftMargins()).isEmpty();
    }

    @Test
    public void tabs(CodeInsightTestFixture fixture) throws Exception {
        addConfig(fixture, "", """
            root = true
            [*]
            indent_style = tab
            [wide*]
            indent_size = 2
            tab_width = 8
            [size*]
            indent_style = space
            indent_size = tab
            tab_width = 6
            """);
        CommonCodeStyleSettings.IndentOptions indents = getIndents(addFile(fixture, "a.sand", ""));
        assertThat(indents.USE_TAB_CHARACTER).isTrue();
        assertThat(indents.INDENT_SIZE).as("one tab of the language").isEqualTo(4);
        assertThat(indents.TAB_SIZE).isEqualTo(4);

        indents = getIndents(addFile(fixture, "wide.sand", ""));
        assertThat(indents.INDENT_SIZE).as("one tab").isEqualTo(8);
        assertThat(indents.TAB_SIZE).isEqualTo(8);

        indents = getIndents(addFile(fixture, "size.sand", ""));
        assertThat(indents.USE_TAB_CHARACTER).isFalse();
        assertThat(indents.INDENT_SIZE).isEqualTo(6);
    }

    /**
     * The options which are not told stay the ones of the language, they were the ones of the platform before.
     */
    @Test
    public void otherIndentOptionsAreKept(CodeInsightTestFixture fixture) throws Exception {
        CodeStyleValues projectValues = CodeStyle.getSettings(fixture.getProject()).getValues(SandLanguage.INSTANCE);
        projectValues.set(StandardCodeStyle.LABEL_INDENT_SIZE, 2);
        projectValues.set(StandardCodeStyle.TAB_SIZE, 6);
        try {
            addConfig(fixture, "", "root = true\n[*]\nindent_style = tab\n");
            CommonCodeStyleSettings.IndentOptions indents = getIndents(addFile(fixture, "a.sand", ""));
            assertThat(indents.LABEL_INDENT_SIZE).isEqualTo(2);
            assertThat(indents.TAB_SIZE).isEqualTo(6);
            assertThat(indents.INDENT_SIZE).isEqualTo(6);
        }
        finally {
            projectValues.reset(StandardCodeStyle.LABEL_INDENT_SIZE);
            projectValues.reset(StandardCodeStyle.TAB_SIZE);
        }
    }

    @Test
    public void changesOfTheFileAreSeen(CodeInsightTestFixture fixture) throws Exception {
        PsiFile file = addFile(fixture, "a.sand", "");
        assertThat(getIndents(file).INDENT_SIZE).as("no file yet").isEqualTo(4);

        VirtualFile config = addConfig(fixture, "", "root = true\n[*]\nindent_size = 3\n");
        assertThat(getIndents(file).INDENT_SIZE).as("created").isEqualTo(3);

        WriteAction.run(() -> config.setBinaryContent("root = true\n[*]\nindent_size = 5\n".getBytes(StandardCharsets.UTF_8)));
        assertThat(getIndents(file).INDENT_SIZE).as("changed").isEqualTo(5);

        WriteAction.run(() -> config.setBinaryContent("root = true\n[*\nindent_size = 6\n".getBytes(StandardCharsets.UTF_8)));
        assertThat(getIndents(file).INDENT_SIZE).as("broken").isEqualTo(4);

        WriteAction.run(() -> config.setBinaryContent("root = true\n[b.sand]\nindent_size = 7\n".getBytes(StandardCharsets.UTF_8)));
        VirtualFile virtualFile = ReadAction.compute(file::getVirtualFile);
        assertThat(getIndents(file).INDENT_SIZE).as("not for this name").isEqualTo(4);
        WriteAction.run(() -> virtualFile.rename(this, "b.sand"));
        assertThat(getIndents(file).INDENT_SIZE).as("renamed").isEqualTo(7);

        WriteAction.run(() -> config.delete(this));
        assertThat(getIndents(file).INDENT_SIZE).as("deleted").isEqualTo(4);
    }

    @Test
    public void turnedOff(CodeInsightTestFixture fixture) throws Exception {
        CodeStyleSettings projectSettings = CodeStyle.getSettings(fixture.getProject());
        addConfig(fixture, "", "root = true\n[*]\nindent_size = 3\ninsert_final_newline = true\n");
        PsiFile file = addFile(fixture, "a.sand", "");
        assertThat(getIndents(file).INDENT_SIZE).isEqualTo(3);

        EditorConfigSettings.setEnabled(projectSettings, false);
        projectSettings.getModificationTracker().incModificationCount();
        try {
            assertThat(getSettings(file)).isSameAs(projectSettings);
            assertThat(save(fixture, file, "class A{}")).isEqualTo("class A{}".getBytes(StandardCharsets.UTF_8));
        }
        finally {
            EditorConfigSettings.setEnabled(projectSettings, true);
            projectSettings.getModificationTracker().incModificationCount();
        }
        assertThat(getIndents(file).INDENT_SIZE).isEqualTo(3);
    }

    /**
     * As the versions before the properties have written it.
     */
    @Test
    public void turnedOffByOldSettings() throws Exception {
        CodeStyleSettings settings = new CodeStyleSettings();
        assertThat(EditorConfigSettings.isEnabled(settings)).isTrue();
        assertThat(settings.getState().getGroup("editorconfig")).as("the default").isNull();

        settings.loadState(CodeStyleXml.readScheme(JDOMUtil.load(new StringReader("""
            <value version="173">
              <editorconfig>
                <option name="ENABLED" value="false" />
              </editorconfig>
            </value>
            """))));
        assertThat(EditorConfigSettings.isEnabled(settings)).isFalse();
        assertThat(EditorConfigSettings.isEnabled(settings.clone())).as("the settings dialog edits a copy").isFalse();

        CodeStyleSchemeState state = settings.getState();
        assertThat(state.xml).as("nothing is left as xml").isNull();
        CodeStyleSettings again = new CodeStyleSettings();
        again.loadState(state);
        assertThat(EditorConfigSettings.isEnabled(again)).isFalse();
        assertThat(again).isEqualTo(settings);
    }

    @Test
    public void spacesAndLinesOnSaving(CodeInsightTestFixture fixture) throws Exception {
        addConfig(fixture, "", """
            root = true
            [*]
            end_of_line = crlf
            insert_final_newline = true
            trim_trailing_whitespace = true
            [keep*]
            end_of_line = lf
            insert_final_newline = false
            trim_trailing_whitespace = false
            """);
        assertThat(save(fixture, addFile(fixture, "a.txt", ""), "a  \nb")).asString(StandardCharsets.UTF_8).isEqualTo("a\r\nb\r\n");
        assertThat(save(fixture, addFile(fixture, "keep.txt", ""), "a  \nb")).asString(StandardCharsets.UTF_8).isEqualTo("a  \nb");
    }

    @Test
    public void charsetOnSaving(CodeInsightTestFixture fixture) throws Exception {
        addConfig(fixture, "", """
            root = true
            [latin*]
            charset = latin1
            [bom*]
            charset = utf-8-bom
            [wide*]
            charset = utf-16le
            """);
        assertThat(save(fixture, addFile(fixture, "latin.txt", "a"), "\u00fc")).isEqualTo("\u00fc".getBytes(StandardCharsets.ISO_8859_1));
        assertThat(save(fixture, addFile(fixture, "bom.txt", "a"), "\u00fc")).isEqualTo("\uFEFF\u00fc".getBytes(StandardCharsets.UTF_8));
        assertThat(save(fixture, addFile(fixture, "wide.txt", "a"), "\u00fc"))
            .as("a file in this charset always has the mark").isEqualTo("\uFEFF\u00fc".getBytes(StandardCharsets.UTF_16LE));
        assertThat(save(fixture, addFile(fixture, "latin2.txt", "a"), "\u20bf")).as("latin1 does not know the character")
            .isEqualTo("\u20bf".getBytes(StandardCharsets.UTF_8));
    }

    @Test
    public void statusBar(CodeInsightTestFixture fixture) throws Exception {
        addConfig(fixture, "", "root = true\n[*.sand]\nindent_size = 3\n[*.txt]\nmax_line_length = 50\n");
        VirtualFile inner = addConfig(fixture, "in/", "[*]\nindent_size = 5\n");
        assertThat(inner.isValid()).isTrue();

        assertThat(getActionCount(addFile(fixture, "a.sand", ""), true)).as("one file to open").isEqualTo(1);
        assertThat(getActionCount(addFile(fixture, "in/a.sand", ""), true)).as("a group of them").isEqualTo(1);
        assertThat(getActionCount(addFile(fixture, "a.txt", ""), false)).as("the indents are not the ones of the file").isEqualTo(1);
    }

    private static int getActionCount(PsiFile file, boolean hasIndents) {
        return ReadAction.compute(() -> {
            CodeStyleFileLayer layer = CodeStyle.getSettings(file).getFileLayer();
            CodeStyleStatusBarUIContributor contributor = layer.getModifier().getStatusBarUiContributor(layer, file);
            assertThat(contributor.getIcon()).isNotNull();
            assertThat(contributor.createDisableAction(file.getProject())).isNotNull();
            assertThat(((IndentStatusBarUIContributor) contributor).isShowFileIndentOptionsEnabled())
                .isEqualTo(!hasIndents);
            return contributor.getActions(file).length;
        });
    }

    /**
     * @return the bytes of the file after its text is changed and saved
     */
    private static byte[] save(CodeInsightTestFixture fixture, PsiFile file, String text) throws Exception {
        Project project = fixture.getProject();
        Document document = ReadAction.compute(() -> PsiDocumentManager.getInstance(project).getDocument(file));
        WriteAction.run(() -> project.getApplication().getInstance(TransferredWriteActionService.class)
            .runOnEdtWithTransferredWriteActionAndWait(() -> CommandProcessor.getInstance().newCommand()
                .project(project)
                .run(() -> document.setText(text))));
        project.getUIAccess().giveAndWait(() -> FileDocumentManager.getInstance().saveDocument(document));
        return ReadAction.compute(() -> file.getVirtualFile()).contentsToByteArray();
    }

    private static CodeStyleSettings getSettings(PsiFile file) {
        return ReadAction.compute(() -> CodeStyle.getSettings(file));
    }

    private static CommonCodeStyleSettings.IndentOptions getIndents(PsiFile file) {
        return ReadAction.compute(() -> CodeStyle.getIndentOptions(file));
    }

    private VirtualFile addConfig(CodeInsightTestFixture fixture, String dir, String text) throws Exception {
        PsiFile file = fixture.addFileToProject(myDir + dir + ".editorconfig", text);
        return ReadAction.compute(file::getVirtualFile);
    }

    private PsiFile addFile(CodeInsightTestFixture fixture, String name, String text) throws Exception {
        return fixture.addFileToProject(myDir + name, text);
    }
}
