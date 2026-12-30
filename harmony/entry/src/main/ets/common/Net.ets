import http from '@ohos.net.http';
import socket from '@ohos.net.socket';
import fileIo from '@ohos.file.fs';
import util from '@ohos.util';

export const UDP_PORT: number = 47823;
export const MAGIC: string = 'WENFANCLOUD_DISCOVER';

export function base(ip: string, port: number): string {
  return `http://${ip}:${port}`;
}

export async function ping(ip: string, port: number): Promise<boolean> {
  const req = http.createHttp();
  try {
    const resp = await req.request(`http://${ip}:${port}/api/ping`, {
      method: http.RequestMethod.GET,
      connectTimeout: 4000,
      readTimeout: 4000
    });
    return resp.responseCode === 200;
  } catch (e) {
    return false;
  } finally {
    req.destroy();
  }
}

export async function upload(baseUrl: string, dev: string, cat: string, path: string,
                             mtime: number, rawPath: string): Promise<number> {
  const file: fileIo.File = await fileIo.open(rawPath, fileIo.OpenMode.READ_ONLY);
  let buf: ArrayBuffer;
  try {
    const size: number = (await fileIo.stat(file.fd)).size;
    buf = new ArrayBuffer(size);
    await fileIo.read(file.fd, buf);
  } finally {
    await fileIo.close(file);
  }

  const url = `${baseUrl}/api/upload?dev=${encodeURIComponent(dev)}&cat=${cat}` +
    `&path=${encodeURIComponent(path)}&mtime=${mtime}`;
  const req = http.createHttp();
  try {
    const resp = await req.request(url, {
      method: http.RequestMethod.PUT,
      header: { 'Content-Type': 'application/octet-stream' },
      extraData: buf,
      connectTimeout: 8000,
      readTimeout: 180000
    });
    return resp.responseCode;
  } finally {
    req.destroy();
  }
}

export async function discover(): Promise<string[]> {
  const udp: socket.UDPSocket = socket.constructUDPSocketInstance();
  return new Promise<string[]>((resolve: (v: string[]) => void) => {
    let done: boolean = false;
    const finish = (v: string[]): void => {
      if (done) return;
      done = true;
      try { udp.close(); } catch (e) {}
      resolve(v);
    };
    udp.on('message', (value: socket.SocketMessageInfo) => {
      try {
        const text: string = new util.TextDecoder('utf-8').decodeWithStream(new Uint8Array(value.message));
        const mi: RegExpMatchArray | null = text.match(/"ip"\s*:\s*"?([^",}]+)/);
        const mp: RegExpMatchArray | null = text.match(/"port"\s*:\s*(\d+)/);
        if (mi !== null && mp !== null) finish([mi[1].trim(), mp[1]]);
      } catch (e) {}
    });
    const local: socket.NetAddress = { address: '0.0.0.0', port: 47824, family: 1 };
    const target: socket.NetAddress = { address: '255.255.255.255', port: UDP_PORT, family: 1 };
    udp.bind(local).then((): void => {
      udp.setExtraOptions({ broadcast: true }).then((): void => {
        udp.send({ data: MAGIC, address: target }).catch((): void => finish([]));
      }).catch((): void => finish([]));
    }).catch((): void => finish([]));
    setTimeout((): void => finish([]), 3000);
  });
}