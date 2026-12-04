package com.carti.ribs

/**
 * 셸이 구현하는 기능(셸 기능)을 표시한다. 보안 저장소, HTTP 전송, 시계처럼 OS API가 필요한 기능이다(ADR-0017).
 *
 * 공유 코드가 인터페이스를 정의하고 이 마커를 붙인다. 인터페이스 이름은 역할 이름만 쓴다(`SecureStorage`, `HttpTransport`).
 * 화면 입력(클립보드, 파일 선택)은 셸 기능이 아니다. 뷰가 처리하고 결과만 액션으로 넘긴다(ADR-0016, ADR-0027).
 */
public interface ShellProvided

