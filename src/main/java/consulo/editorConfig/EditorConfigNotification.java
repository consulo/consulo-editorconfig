package consulo.editorConfig;

import consulo.annotation.component.ExtensionImpl;
import consulo.editorConfig.localize.EditorConfigLocalize;
import consulo.project.ui.notification.NotificationGroup;
import consulo.project.ui.notification.NotificationGroupContributor;

import java.util.function.Consumer;

/**
 * @author VISTALL
 * @since 24/05/2023
 */
@ExtensionImpl
public class EditorConfigNotification implements NotificationGroupContributor {
  public static final NotificationGroup GROUP = NotificationGroup.balloonGroup("editorconfig", EditorConfigLocalize.editorconfig());

  @Override
  public void contribute(Consumer<NotificationGroup> consumer) {
    consumer.accept(GROUP);
  }
}
