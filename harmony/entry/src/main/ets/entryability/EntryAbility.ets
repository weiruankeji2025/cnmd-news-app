/** CNMD NEWS 入口 Ability（Stage 模型），加载首页并接收社交登录回跳。 */
import { AbilityConstant, UIAbility, Want } from '@kit.AbilityKit';
import { hilog } from '@kit.PerformanceAnalysisKit';
import { window } from '@kit.ArkUI';

const TAG: string = 'cnmdnews';

export default class EntryAbility extends UIAbility {
  private handleSocialWant(want: Want): void {
    const uri: string = want.uri ?? '';
    if (uri.startsWith('cnmdnews://auth')) {
      const match: RegExpMatchArray | null =
        uri.match(/[?&]code=([^&]+)/);
      if (match !== null && match.length > 1) {
        AppStorage.setOrCreate<string>('socialCode',
          decodeURIComponent(match[1]));
      }
    }
  }

  onCreate(want: Want, launchParam: AbilityConstant.LaunchParam): void {
    hilog.info(0x0000, TAG, 'EntryAbility onCreate');
    this.handleSocialWant(want);
  }

  onNewWant(want: Want, launchParam: AbilityConstant.LaunchParam): void {
    hilog.info(0x0000, TAG, 'EntryAbility onNewWant');
    this.handleSocialWant(want);
  }

  onDestroy(): void {
    hilog.info(0x0000, TAG, 'EntryAbility onDestroy');
  }

  onWindowStageCreate(windowStage: window.WindowStage): void {
    windowStage.loadContent('pages/Index', (err) => {
      if (err.code) {
        hilog.error(0x0000, TAG, 'loadContent failed: %{public}s',
          JSON.stringify(err));
        return;
      }
      hilog.info(0x0000, TAG, 'loadContent succeeded');
    });
  }

  onWindowStageDestroy(): void {
    hilog.info(0x0000, TAG, 'EntryAbility onWindowStageDestroy');
  }

  onForeground(): void {
    hilog.info(0x0000, TAG, 'EntryAbility onForeground');
  }

  onBackground(): void {
    hilog.info(0x0000, TAG, 'EntryAbility onBackground');
  }
}
