"""Generate the offline Korean guide and assemble the v0.3.0 distribution."""
from pathlib import Path
import base64, hashlib, io, zipfile

root = Path(__file__).resolve().parent
out = root / 'dist'
def screen(name, caption):
    data = (root / 'docs' / (name + '.png')).read_bytes()
    assert data.startswith(b'\x89PNG')
    src = 'data:image/png;base64,' + base64.b64encode(data).decode('ascii')
    return f'<figure><img src="{src}" alt="{caption}"><figcaption>{caption}</figcaption></figure>'

guide = f"""<!doctype html>
<html lang="ko"><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>NEEV 신호등 · 휴대폰과 차량 설정</title>
<style>
*{{box-sizing:border-box}}body{{margin:0;background:#f0f4f7;color:#172940;font:16px/1.72 -apple-system,BlinkMacSystemFont,'Apple SD Gothic Neo','Malgun Gothic',sans-serif;word-break:keep-all;overflow-wrap:anywhere}}
main{{max-width:880px;margin:auto;padding:24px 18px 44px}}
header,section{{padding:clamp(20px,4vw,38px);border-radius:22px;margin-bottom:18px;background:white}}
header{{color:white;background:#102438}}header strong,header small{{color:#72ecd1}}h1,h2,h3,p,figure{{margin:0}}
h1{{font-size:clamp(29px,4vw,40px);letter-spacing:-.04em;line-height:1.3;margin:9px 0 19px}}
h2{{font-size:24px;line-height:1.4;margin:0 0 14px}}h2 b{{color:#007465;margin-right:12px;font-size:18px}}h3{{font-size:18px;margin-top:14px}}
ol,ul{{padding-left:23px;margin:0}}li{{margin-bottom:10px}}li::marker,strong,a{{color:#006858;font-weight:700}}
p+p{{margin-top:12px}}.key{{border-left:4px solid #007767;font-weight:700;color:#07594e;background:#e5f6f1;padding:12px 17px;margin:17px 0}}.pair{{display:grid;grid-template-columns:1fr 1fr;gap:20px;margin:24px auto 0;max-width:644px}}
figure{{text-align:center}}img{{display:block;width:100%;border-radius:14px;border:1px solid #dce5eb}}figcaption{{font-size:13px;color:#435a6e;margin:8px 0}}.warn{{background:#fff3dc;color:#643c0b}}.foot{{color:#536578;font-size:14px;padding:0 10px}}
@media(max-width:550px){{.pair{{grid-template-columns:1fr;max-width:322px}}}}
@media print{{body{{background:white;font-size:12px}}main{{padding:0}}section,header{{padding:14px;margin:0}}header,header small,header strong{{background:white;color:#102438}}.pair{{display:flex;justify-content:center}}img{{width:160px}}figure,.pair,li{{break-inside:avoid}}}}
</style><main>
<header><small>NEEV 신호등　/　0.3.0 시험용</small><h1>휴대폰과 차량 연결하기</h1>
<p>현재 지원되는 앱<br><strong>네이버 지도</strong></p>
<p><strong>현재는 차량에서 블루투스 오디오로 음악을 재생할 때만 사용하실 수 있습니다.</strong></p>
<p>휴대폰 내비 안내음을 듣고 싶지 않으시면 네이버 지도 앱 설정에서 안내음을 직접 꺼 주세요.</p>
<p>기존 사용자는 <strong>휴대폰 앱을 먼저</strong> 업데이트한 뒤 차량 앱을 설치해 주세요. 디자인을 바꾸려면 양쪽 모두 0.3.0이 필요합니다.</p></header>
<section><h2><b>01</b>휴대폰에서 신호 판독 켜기</h2>
<p>Android 14 이상 휴대폰에 네이버 지도와 <strong>NEEV-Signal-Phone.apk</strong>를 설치해 주세요. NEEV 신호등의 <strong>접근성 설정 열기</strong>를 누르세요.</p>
<div class="key">접근성 → 설치된 앱 → NEEV 신호등 → 사용함으로 변경 → 허용</div>
<p>앱에 돌아와 <strong>접근성 서비스 켜짐</strong>을 확인해 주세요. 차량이 없어도 휴대폰에서 먼저 확인하실 수 있습니다.</p>
<h3>갤럭시 스크린 커튼 준비</h3>
<p>화면을 가리고 싶다면 앱 아래쪽의 <strong>Galaxy Store에서 설치</strong>를 누르세요. 설치 후에는 <strong>디스플레이 어시스턴트 열기</strong>가 표시됩니다. 디스플레이 어시스턴트에서 <strong>스크린 커튼 → 측면 버튼 두 번 누르기</strong>를 활성화해 주세요. 빠른 설정에 스크린 커튼 버튼도 추가할 수 있습니다.</p>
<p><a href="https://galaxystore.samsung.com/detail/com.samsung.android.displayassistant">Galaxy Store에서 디스플레이 어시스턴트 보기</a></p>
{screen('examples/phone','휴대폰 설정과 팝업 디자인 선택 예시')}</section>
<section><h2><b>02</b>차량과 휴대폰을 서로 선택하기</h2>
<ol>
<li>정차 상태에서 휴대폰과 차량을 블루투스로 페어링해 주세요.</li>
<li>별도 USB 최상위에 <strong>NEEV-Signal-NEMESIS-USB.zip</strong>을 풀어 주세요. 최상위에는 NEMESIS.data 파일과 packages 폴더가 있어야 합니다. 폴더 안의 ZIP은 풀지 마세요.</li>
<li>차량에서 NEMESIS로 설치한 뒤 <strong>NEEV 신호등 → 페어링된 휴대폰 선택</strong>에서 사용할 휴대폰을 고르세요. 선택한 휴대폰 한 대의 신호만 받습니다. 수신을 켜 두면 재부팅 후에도 같은 휴대폰의 연결을 기다립니다.</li>
<li>휴대폰에서 <strong>NEEV 신호등 → 페어링된 차량 선택 → 근처 기기 허용</strong>을 누르고 해당 차량을 고르세요.</li>
<li>휴대폰의 <strong>차량 연결됨</strong> 표시를 확인하고 차량에서 <strong>블루투스 오디오</strong>로 음악을 재생한 뒤 순정 내비를 열어 주세요. 블루투스 음악이 재생되더라도 신호 연결은 따로 확인해 주세요.</li>
</ol>
<h3>다른 휴대폰으로 바꾸려면</h3>
<p>차량에서 <strong>휴대폰 변경</strong>을 눌러 주세요. 기기 이름과 블루투스 주소 끝자리를 함께 표시합니다. 새 휴대폰을 고르면 이전 기기의 신호 수신을 중단합니다. 차량의 음악 재생 기기는 바꾸지 않습니다.</p>
<p class="key">‘수신 기기로 선택됨’은 저장된 기기입니다. ‘블루투스 연결됨’은 일반 연결 상태이며, 신호 전송이 시작되면 ‘NEEV 신호등 연결됨’으로 표시합니다.</p>
<p>목록에는 열었을 때의 상태가 표시됩니다. 차량에서 상태 조회를 지원하지 않으면 ‘연결 상태 미확인’으로 표시합니다. 휴대폰이 ‘등록 기기’로 분류돼도 선택할 수 있습니다.</p>
{screen('examples/picker','차량에서 신호를 보낼 휴대폰을 고르는 예시')}
{screen('examples/car','차량 앱에서 연결을 확인하는 예시')}
</section>
<section><h2><b>03</b>휴대폰에서 차량 팝업 고르기</h2>
<div class="key">NEEV 신호등 → 차량 팝업 디자인 → 변경 → A~F 중 선택 → 닫기</div>
<p>적색, 황색, 직진, 좌회전과 직진 동시 점등을 눌러 비교해 보세요. 선택한 디자인은 바로 저장됩니다. 차량과 연결되면 다음 응답에 디자인 번호가 포함됩니다. 예시 신호는 전송하지 않습니다.</p>
<p>기본값은 켜진 등에만 흰 테두리를 표시하는 <strong>B · 점등 테두리형</strong>입니다. A~D는 등 위치를 유지하며 E와 F는 켜진 신호만 표시합니다. F에는 신호 이름도 표시됩니다.</p>
{screen('../design/traffic-light/compare','A~F 디자인 예시 · 실제 차량 캡처가 아닙니다.')}
<p>차량 앱의 ‘기본 예시’는 연결 전의 B형 견본입니다. 연결 후에는 ‘표시 예시’ 옆에서 선택한 디자인 문자를 확인할 수 있습니다.</p>
</section>
<section><h2><b>04</b>네이버 지도에서 안전운행 시작하기</h2>
<p>휴대폰에서 <strong>네이버 지도 → 내비게이션 → 안전운행</strong>을 켜세요. 지도는 세로로 유지해 주세요. 음악만 들으시려면 네이버 지도 앱 설정에서 <strong>안내음</strong>을 직접 꺼 주세요.</p>
<div class="key">갤럭시에서 안전운행 시작 → 측면 버튼 두 번 누르기 → 스크린 커튼 실행</div>
<p>01단계에서 단축키를 설정하셨다면 지도를 켠 상태에서 측면 버튼을 두 번 빠르게 눌러 화면 전력 소모를 줄일 수 있습니다. 빠른 설정에 등록하셨다면 지도 오른쪽 위 <strong>스크린 커튼 ▾</strong>을 누른 다음 빠른 설정에서 <strong>스크린 커튼</strong>을 눌러 주세요.</p>
<p>커튼은 잠금 해제 상태에서 화면만 가립니다. 시험한 갤럭시에서는 화면을 두 번 터치하면 해제됐습니다. 홈으로 이동하거나 화면을 잠그면 판독이 중단됩니다. 삼성 기기와 앱 버전에 따라 사용이 제한될 수 있습니다.</p>
<h3>팝업은 언제 나타나나요?</h3><p>네이버 지도에 신호가 나타나고 차량의 순정 내비가 전면에 있을 때 표시하도록 만들었습니다. 읽을 수 있는 숫자가 없으면 색만 표시합니다. 마지막 판독 후 1.5초가 지나거나 신호가 사라지면 팝업을 숨깁니다.</p>
{screen('examples/map-night','야간 표시 예시 · 좌회전과 직진 15초')}
{screen('examples/map-day','주간 표시 예시 · 적색 42초')}
</section>
<section><h2><b>05</b>중지하거나 다시 연결하기</h2>
<ul><li>휴대폰의 <strong>판독 및 차량 전송 종료</strong>를 누르면 접근성 서비스가 꺼집니다. 다시 사용할 때 01단계에서 서비스를 켜 주세요.</li>
<li>차량의 <strong>수신 끄기</strong>로 자동 시작을 중지하거나 <strong>선택 해제</strong>로 지정한 휴대폰을 지워 주세요.</li>
<li>연결이 안 되면 양쪽 기기 선택과 근처 기기 권한, 수신 상태를 확인하세요. 지도에 신호가 보이지 않는 경우에는 NEEV에도 표시되지 않습니다.</li></ul></section>
<section class="warn">정차 상태에서 설정하고 반드시 도로의 실제 신호를 확인하세요. 이 안내서의 지도와 화면은 설명용 예시입니다. 차종과 펌웨어에 따라 실제 화면과 동작은 달라질 수 있습니다.</section>
<section><h2>비상업적 사용만 허용합니다</h2>
<p>상업적 용도로 사용하거나 재사용할 수 없습니다. 개인 패키지에 포함하실 때는 사용한 버전과 해당 버전의 원본 소스 링크를 함께 첨부해 주세요.</p>
<p class="key">NEEV 신호등 v0.3.0<br><a href="https://github.com/neev-c5g/neev-signal/tree/v0.3.0">https://github.com/neev-c5g/neev-signal/tree/v0.3.0</a></p>
<p>라이선스는 버전에 따라 변경될 수 있으니 사용 전 해당 버전의 <a href="https://github.com/neev-c5g/neev-signal/blob/v0.3.0/LICENSE.md">사용 조건</a>을 확인해 주세요.</p></section>
<p class="foot">NEEV는 지도 화면 이미지와 위치를 저장하거나 전송하지 않습니다. 선택한 차량과 신호 상태, 남은 초, 팝업 디자인 번호 및 통신에 필요한 순서·시간 정보만 주고받습니다.</p></main></html>"""
assert guide.count('data:image/png;base64,') == 6
name = 'NEEV-설정안내.html'
(out / name).write_text(guide, encoding='utf8')
comparison = 'NEEV-디자인비교.html'
(out / comparison).write_bytes((root / 'design/traffic-light/compare.html').read_bytes())
examples = 'NEEV-Signal-Examples.html'
(out / examples).write_bytes((root / 'docs/examples' / examples).read_bytes())
(out / 'LICENSE.md').write_bytes((root / 'LICENSE.md').read_bytes())
names = ['NEEV-Signal-Phone.apk', 'NEEV-Signal-NEMESIS-USB.zip', name, comparison, examples, 'LICENSE.md']
package = out / 'NEEV-Signal-0.3.0.zip'
with zipfile.ZipFile(package, 'w', compression=zipfile.ZIP_DEFLATED) as z:
    for n in names:
        z.write(out/n,n)
with zipfile.ZipFile(package) as z:
    assert z.testzip() is None and z.namelist()==names
    with zipfile.ZipFile(io.BytesIO(z.read(names[1]))) as usb:
        with zipfile.ZipFile(io.BytesIO(usb.read('packages/kr.neev.signalcar.zip'))) as car:
            assert car.read('app/NEEV-Signal-Car.apk') == (out/'NEEV-Signal-Car.apk').read_bytes()
            assert car.read('NEMESIS.data')==(root/'car/NEMESIS.data').read_bytes()
        (out/'kr.neev.signalcar.zip').write_bytes(usb.read('packages/kr.neev.signalcar.zip'))
files = [out/n for n in (names[0], names[1], 'kr.neev.signalcar.zip', examples, 'LICENSE.md')] + [package]
(out/'SHA256SUMS').write_text(''.join(hashlib.sha256(p.read_bytes()).hexdigest()+'  '+p.name+'\n' for p in files))
print('Verified guide, combined download, car package and embedded APK')
