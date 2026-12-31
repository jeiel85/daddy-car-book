# 아빠 차 차계부

![아빠 차 차계부](docs/assets/feature-graphic.png)

주유와 정비를 적어 두면 연비와 소모품 교체 시기를 알려 주는 안드로이드 차계부입니다. 기록은 휴대폰 안에만 저장되고, 앱에는 인터넷 권한이 없습니다.

## 기능

- **주유·충전**: 금액, 단가, 양 가운데 둘만 적으면 나머지를 계산합니다. 연비는 가득 채운 두 번 사이로만 세고, 덜 채운 주유는 다음에 함께 셉니다. 빠뜨린 주유가 있으면 그 구간은 빼서 틀린 연비를 보이지 않습니다
- **정비·지출·주행거리**: 한 번에 여러 정비 항목, 보험·세차·통행료 같은 지출, 주유 없이 주행거리만 적기. 앞뒤 기록과 맞지 않는 주행거리는 저장하기 전에 묻습니다
- **챙길 일**: 소모품은 거리와 기간 중 먼저 오는 쪽으로, 보험 만기와 검사는 날짜로 챙깁니다. 거리로 바꾸는 부품은 지금까지 달린 속도로 언제쯤인지 짐작합니다. 일주일 전과 당일 아침에 알립니다
- **카드 문자 읽기**: 결제 문자를 공유하거나 복사하면 금액, 날짜, 주유소를 채웁니다. 문자함을 읽는 권한은 쓰지 않습니다
- **통계**: 달마다 쓴 돈, 쓴 곳, 1km마다 든 돈, 연비 흐름
- **파일**: 고른 파일에 자동 백업(쓰고 나서 다시 읽어 확인), 되살리기와 되돌리기, 엑셀(.xlsx)·CSV 가져오기, CSV 내보내기, 정비 이력 PDF
- 차 여러 대, 전기차(km/kWh), 홈 화면 위젯, 앱 바로가기, 어두운 화면

## 구조

MVVM 한 모듈입니다. 화면은 상태를 받아 그리고, 바꾸는 일은 `LedgerActions`로만 부탁합니다.

| 패키지 | 맡은 일 |
| --- | --- |
| `domain` | 화면과 저장소를 모르는 규칙. 연비(`FuelMath`), 교체 시기(`Cares`), 카드 문자(`ReceiptParser`), 통계, 표·백업 형식, 1.0 장부 바꾸기(`OldBook`) |
| `data` | Room 표와 마이그레이션, `LedgerRepository`(여러 표를 함께 바꾸는 일은 모두 트랜잭션), 설정, 파일 읽고 쓰기 |
| `notification` | 장부에서 울릴 알람을 계산해 맞추고, 울릴 때 장부를 다시 읽어 글을 만듦 |
| `report`, `widget` | 정비 이력 PDF, 홈 화면 위젯 |
| `viewmodel` | 장부를 화면용 `Book`으로 정리, 저장·되돌리기·백업 흐름 |
| `ui` | `theme`(색·글꼴), `components`(입력칸·번호판·주행거리계), `screens`(화면) |

지킬 것

- 데이터베이스를 바꾸면 버전을 올리고 마이그레이션과 `MigrationTest`를 함께 고칩니다. `app/schemas/`에 표 구조가 남습니다. 장부를 비우고 새로 만드는 방식(`fallbackToDestructiveMigration`)은 쓰지 않습니다.
- 차를 넣을 때 `REPLACE`를 쓰지 않습니다. 외래 키 때문에 그 차의 기록이 함께 지워집니다.
- 모르는 값은 0이 아니라 비워 둡니다. 주행거리 0km나 주유량 0L가 섞이면 연비와 교체 시기가 틀어집니다.
- 색은 기록의 종류와 급한 정도에만 쓰고, 옆에 늘 아이콘이나 글을 둡니다.

## 빌드와 확인

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

JDK 21이 필요합니다. 시험은 모든 화면을 `app/build/screens/`에 그림으로 남기며, CI에서는 `screens` 산출물로 받습니다.

- Application ID: `com.jeiel85.daddycarbook`
- 버전: 2.0.0 (`versionCode` 3), minSdk 24, targetSdk 36
- 릴리스 서명 파일은 `.keystore/`에만 두고 Git에 넣지 않습니다. 서명 값은 `KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD` 환경 변수로 넘깁니다.
- `./gradlew :app:exportReleaseToDesktop`은 Play용 AAB와 릴리스 노트를 바탕화면 Build 폴더로 내보냅니다.

## 글꼴과 그림

- Pretendard: SIL Open Font License 1.1. 필요한 글자만 추려 이름을 바꿔 넣었고, 전문은 `app/src/main/assets/licenses/`에 있습니다.
- 아이콘 원본: `art/icon-1024.png`

## 라이선스

모든 권리를 보유합니다. 저장소는 공개돼 있지만 오픈소스가 아닙니다. 자세한 조건은 [LICENSE](LICENSE)에 있습니다.
