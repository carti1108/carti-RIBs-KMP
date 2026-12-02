import XCTest

/// 피처 4개를 지나는 흐름. Android `MultiFeatureFlowTest`, 웹 `App.test.tsx`와 같은 시나리오다.
final class MultiFeatureFlowUITests: XCTestCase {
    private var app: XCUIApplication!

    override func setUp() {
        continueAfterFailure = false
        app = XCUIApplication()
        // 앞 테스트가 Keychain에 남긴 로그인 이름을 지우고 시작한다.
        app.launchArguments = ["-resetSavedSession", "YES"]
        app.launch()
        // 첫 화면은 Keychain에서 이름을 읽은 뒤 붙는다.
        XCTAssertTrue(app.buttons["loginButton"].waitForExistence(timeout: 5))
    }

    func testBlankLoginShowsError() {
        app.buttons["loginButton"].tap()

        XCTAssertEqual(app.staticTexts["errorLabel"].label, "이름을 입력하세요")
    }

    func testSignupThenTodoThenSettingsThenLogout() {
        app.buttons["signupLink"].tap()
        let field = app.textFields["nameField"]
        XCTAssertTrue(field.waitForExistence(timeout: 2))
        field.tap()
        field.typeText("carti")
        app.buttons["signupButton"].tap()

        XCTAssertTrue(app.staticTexts["welcomeLabel"].waitForExistence(timeout: 2))
        XCTAssertEqual(app.staticTexts["welcomeLabel"].label, "carti님의 할 일")
        // 목록은 샘플 서버에서 비동기로 불러온다
        XCTAssertTrue(app.buttons["todoRow-1"].waitForExistence(timeout: 2))
        app.buttons["todoRow-1"].tap()

        app.buttons["settingsButton"].tap()
        XCTAssertEqual(app.staticTexts["settingsUserLabel"].label, "carti(으)로 로그인됨")
        app.buttons["closeButton"].tap()

        // 설정에 가려져 있던 동안에도 할 일 RIB은 붙어 있었으므로 체크가 남는다.
        XCTAssertEqual(app.buttons["todoRow-1"].value as? String, "done")

        app.buttons["settingsButton"].tap()
        app.buttons["logoutButton"].tap()
        XCTAssertTrue(app.buttons["loginButton"].waitForExistence(timeout: 2))
    }

    /// 로그인한 이름을 Keychain에 두고 다시 실행하면 로그인을 건너뛴다(ADR-0017). Android `SavedSessionFlowTest`와 같다.
    func testRelaunchAfterLoginSkipsLoginUntilLogout() {
        let field = app.textFields["nameField"]
        XCTAssertTrue(field.waitForExistence(timeout: 2))
        field.tap()
        field.typeText("carti")
        app.buttons["loginButton"].tap()
        XCTAssertTrue(app.staticTexts["welcomeLabel"].waitForExistence(timeout: 2))

        app.terminate()
        app.launchArguments = []
        app.launch()
        XCTAssertTrue(app.staticTexts["welcomeLabel"].waitForExistence(timeout: 5))
        XCTAssertEqual(app.staticTexts["welcomeLabel"].label, "carti님의 할 일")

        app.buttons["settingsButton"].tap()
        app.buttons["logoutButton"].tap()
        XCTAssertTrue(app.buttons["loginButton"].waitForExistence(timeout: 2))

        app.terminate()
        app.launch()
        XCTAssertTrue(app.buttons["loginButton"].waitForExistence(timeout: 5))
    }
}
