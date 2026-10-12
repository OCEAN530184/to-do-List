# 투두 (Android)

Kotlin + Jetpack Compose + Room 으로 만드는 투두 앱입니다.

## 1단계에 들어 있는 것
- 프로젝트 뼈대 / GitHub Actions 자동 APK 빌드
- 데이터 저장소(Room): 할 일, 카테고리, 메모, 하위 작업, 날짜별 완료 기록
- 반복·날짜 지정 로직 (`domain/Recurrence.kt`): 월/주/일/무기한, 요일 지정, 매월 N일, 날짜별 완료 기록
- 임시 "오늘" 화면: 할 일 추가 / 체크(취소선) / 삭제, 완료는 뒤로, 시간 있는 일은 시간순

## APK 받는 방법
1. GitHub 저장소에 이 폴더의 파일을 모두 올립니다. (`.github` 폴더 포함)
2. 저장소의 **Actions** 탭 → **Build APK** 실행이 끝날 때까지 기다립니다. (처음엔 5~10분)
3. 완료된 실행 화면 맨 아래 **Artifacts** 의 `todo-debug-apk` 를 내려받습니다.
4. zip을 풀면 `app-debug.apk` 가 나옵니다. 폰으로 옮겨 설치하세요.
