import abilityAccessCtrl, { Permissions } from '@ohos.abilityAccessCtrl';
import photoAccessHelper from '@ohos.file.photoAccessHelper';
import dataSharePredicates from '@ohos.data.dataSharePredicates';
import preferences from '@ohos.data.preferences';
import common from '@ohos.app.ability.common';
import promptAction from '@ohos.promptAction';
import { ping, upload, discover, base } from '../common/Net';

const PERMS: Permissions[] = ['ohos.permission.READ_IMAGEVIDEO'];

@Entry
@Component
struct Index {
  @State ip: string = '';
  @State port: number = 47880;
  @State device: string = 'harmony-phone';
  @State logs: string[] = [];
  @State running: boolean = false;
  @State uploaded: number = 0;
  private store: preferences.Preferences | null = null;
  private timer: number = -1;

  aboutToAppear(): void {
    this.store = preferences.getPreferencesSync(getContext(this) as common.UIAbilityContext, { name: 'wfcloud' });
    this.ip = this.store.getSync('ip', '') as string;
    this.port = this.store.getSync('port', 47880) as number;
    this.device = this.store.getSync('dev', 'harmony-phone') as string;
    this.uploaded = this.store.getSync('count', 0) as number;
    this.log('文凡云鸿蒙端已就绪');
    this.autoConnect();
  }

  async autoConnect(): Promise<void> {
    if (this.ip.length > 0 && await ping(this.ip, this.port)) {
      this.log('已连接 ' + base(this.ip, this.port));
      return;
    }
    await this.doDiscover();
  }

  aboutToDisappear(): void {
    if (this.timer > 0) clearInterval(this.timer);
  }

  log(s: string): void {
    const d = new Date();
    const t = `${d.getHours().toString().padStart(2, '0')}:${d.getMinutes().toString().padStart(2, '0')}:` +
      `${d.getSeconds().toString().padStart(2, '0')}`;
    this.logs = [`${t}  ${s}`].concat(this.logs).slice(0, 80);
  }

  save(): void {
    if (!this.store) return;
    this.store.putSync('ip', this.ip);
    this.store.putSync('port', this.port);
    this.store.putSync('dev', this.device);
    this.store.putSync('count', this.uploaded);
    this.store.flush();
  }

  async askPermission(): Promise<boolean> {
    const at = abilityAccessCtrl.createAtManager();
    try {
      const res = await at.requestPermissionsFromUser(getContext(this) as common.UIAbilityContext, PERMS);
      return res.authResults.length > 0 && res.authResults[0] === 0;
    } catch (e) {
      return false;
    }
  }

  async doDiscover(): Promise<void> {
    this.log('正在局域网搜索服务器…');
    const r = await discover();
    if (r.length === 2) {
      this.ip = r[0];
      this.port = Number(r[1]);
      this.save();
      this.log(`已发现 ${r[0]}:${r[1]}`);
    } else {
      this.log('没找到服务器，确认电脑端已启动且在同一 WiFi');
    }
  }

  async doTest(): Promise<void> {
    this.save();
    const ok = await ping(this.ip, this.port);
    this.log(ok ? '连接成功' : '连接失败，检查 IP 与防火墙');
  }

  async backupOnce(): Promise<void> {
    if (this.ip.length === 0) {
      this.log('请先填写服务器 IP');
      return;
    }
    const url = base(this.ip, this.port);
    if (!await ping(this.ip, this.port)) {
      this.log('连不上，正在自动搜索服务器…');
      await this.doDiscover();
      if (!await ping(this.ip, this.port)) {
        this.log('服务器不可达，稍后重试');
        return;
      }
    }
    const helper = photoAccessHelper.getPhotoAccessHelper(getContext(this) as common.UIAbilityContext);
    const dp = new dataSharePredicates.DataSharePredicates();
    dp.limit(200, 0);
    const opts: photoAccessHelper.FetchOptions = {
      fetchColumns: ['uri', 'display_name', 'size', 'date_modified'],
      predicates: dp
    };
    try {
      const list = await helper.getAssets(opts);
      let n = 0;
      const count: number = list.getCount();
      for (let i = 0; i < count; i++) {
        const a: photoAccessHelper.PhotoAsset = i === 0 ? await list.getFirstObject() : await list.getNextObject();
        const name: string = a.displayName ? a.displayName : `photo_${i}.jpg`;
        const mod: number = Number(a.get('date_modified'));
        const code: number = await upload(url, this.device, 'photo', name, mod, a.uri);
        if (code === 200 || code === 201) {
          n++;
          this.log(`↑ ${name}`);
        } else {
          this.log(`失败(${code}) ${name}`);
          break;
        }
      }
      if (n > 0) {
        this.uploaded += n;
        this.save();
        this.log(`本次上传 ${n} 个，累计 ${this.uploaded} 个`);
      } else {
        this.log('没有新的照片');
      }
    } catch (e) {
      this.log('读取相册失败: ' + JSON.stringify(e));
    }
  }

  async toggle(): Promise<void> {
    if (this.running) {
      this.running = false;
      if (this.timer > 0) clearInterval(this.timer);
      this.log('已停止自动备份');
      return;
    }
    const ok = await this.askPermission();
    if (!ok) {
      this.log('未授予相册权限，无法备份');
      return;
    }
    this.save();
    this.running = true;
    this.log('自动备份已开启');
    await this.backupOnce();
    this.timer = setInterval(() => {
      if (this.running) this.backupOnce();
    }, 120000);
  }

  @Builder
  field(label: string, value: string, onChange: (v: string) => void, numeric: boolean = false) {
    Column() {
      Text(label).fontSize(12).fontColor('#8B98A9').margin({ bottom: 4 })
      TextInput({ text: value })
        .type(numeric ? InputType.Number : InputType.Normal)
        .backgroundColor('#0B0F14')
        .fontColor('#E6EDF3')
        .borderRadius(10)
        .onChange((v: string) => onChange(v))
    }
    .alignItems(HorizontalAlign.Start)
    .width('100%')
    .margin({ bottom: 10 })
  }

  build() {
    Column() {
      Text('文凡云').fontSize(26).fontWeight(FontWeight.Bold).fontColor('#FFFFFF')
      Text('家庭云 · 鸿蒙端相册自动备份').fontSize(12).fontColor('#8B98A9').margin({ top: 4, bottom: 18 })

      Column() {
        this.field('服务器 IP', this.ip, (v: string) => { this.ip = v.trim(); })
        this.field('端口', this.port.toString(), (v: string) => { this.port = Number(v) || 47880; }, true)
        this.field('设备名', this.device, (v: string) => { this.device = v; })
        Row({ space: 10 }) {
          Button('自动发现').layoutWeight(1).backgroundColor('#2F7BFF').onClick(() => this.doDiscover())
          Button('测试连接').layoutWeight(1).backgroundColor('#2F7BFF').onClick(() => this.doTest())
        }
        .width('100%')
      }
      .padding(16)
      .backgroundColor('#161D26')
      .borderRadius(14)
      .margin({ bottom: 14 })

      Column() {
        Row() {
          Column() {
            Text(this.running ? '● 自动备份运行中' : '○ 自动备份已停止')
              .fontSize(14).fontColor(this.running ? '#7FD6A1' : '#8B98A9')
            Text(`累计上传 ${this.uploaded} 个文件`).fontSize(12).fontColor('#8B98A9').margin({ top: 4 })
          }
          .alignItems(HorizontalAlign.Start).layoutWeight(1)
          Button(this.running ? '停止' : '开始').backgroundColor(this.running ? '#B4453C' : '#2F7BFF')
            .onClick(() => this.toggle())
        }
        .width('100%')
        Button('立即同步一次').width('100%').margin({ top: 12 }).backgroundColor('#2F7BFF')
          .onClick(() => this.backupOnce())
      }
      .padding(16)
      .backgroundColor('#161D26')
      .borderRadius(14)
      .margin({ bottom: 14 })

      Text('运行日志').fontSize(12).fontColor('#8B98A9').margin({ bottom: 6 })
      Scroll() {
        Column() {
          ForEach(this.logs, (item: string) => {
            Text(item).fontSize(11).fontColor('#9FE0B0').fontFamily('monospace')
              .width('100%').margin({ bottom: 2 })
          }, (item: string) => item)
        }
        .alignItems(HorizontalAlign.Start)
      }
      .layoutWeight(1)
      .width('100%')
      .padding(10)
      .backgroundColor('#0B0F14')
      .borderRadius(12)
    }
    .padding(18)
    .width('100%')
    .height('100%')
    .backgroundColor('#0E1218')
  }
}