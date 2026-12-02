package com.carti.ribs

/**
 * 셸이 구현하는 기능(셸 기능)을 표시한다. 보안 저장소, HTTP 전송, 시계처럼 OS API가 필요한 기능이다(ADR-0017).
 *
 * 공유 코드가 인터페이스를 정의하고 이 마커를 붙인다. 인터페이스 이름은 역할 이름만 쓴다(`SecureStorage`, `HttpTransport`).
 * 화면 입력(클립보드, 파일 선택)은 셸 기능이 아니다. 뷰가 처리하고 결과만 리스너로 넘긴다(ADR-0016).
 */
public interface ShellProvided

/**
 * 셸 기능 콜백 호출 하나를 취소하는 손잡이. Swift 셸처럼 `suspend`를 구현할 수 없는 셸이 돌려준다(ADR-0017).
 *
 * 호출한 코루틴이 취소되거나 시간 초과로 끝나면 공유 코드가 [cancel]을 부른다. 이미 끝난 호출에 불러도 된다.
 * 취소할 수 없는 작업이면 아무 일도 하지 않아도 된다. 그 뒤에 온 응답은 공유 코드가 버린다.
 */
public fun interface ShellCall {
    public fun cancel()
}
