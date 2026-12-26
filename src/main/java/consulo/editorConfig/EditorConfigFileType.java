package consulo.editorConfig;

import consulo.editorConfig.icon.EditorConfigIconGroup;
import consulo.editorConfig.localize.EditorConfigLocalize;
import consulo.language.file.LanguageFileType;
import consulo.language.plain.PlainTextLanguage;
import consulo.localize.LocalizeValue;
import consulo.ui.image.Image;

/**
 * @author VISTALL
 * @since 05.05.2024
 */
public class EditorConfigFileType extends LanguageFileType {
  public static final EditorConfigFileType INSTANCE = new EditorConfigFileType();

  private EditorConfigFileType() {
    super(PlainTextLanguage.INSTANCE);
  }

  @Override
  public String getId() {
    return "EDITORCONFIG";
  }

  @Override
  public LocalizeValue getDescription() {
    return EditorConfigLocalize.filetypeDescription();
  }

  @Override
  public Image getIcon() {
    return EditorConfigIconGroup.editorconfig();
  }
}
