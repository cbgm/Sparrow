import Shared
import UIKit

/// Debug builds only: after a crash, the next start shows the error that last-crash.txt holds (CrashReportFile.kt), with
/// a button that copies all of it.
enum CrashReportAlert {
    static func showIfNeeded() {
        guard let report = CrashReportFileKt.takeNewCrashReport() else { return }
        // After the first screen is up, so the dialog has something to show over.
        DispatchQueue.main.asyncAfter(deadline: .now() + 1) {
            let window = UIApplication.shared.connectedScenes
                .compactMap { ($0 as? UIWindowScene)?.keyWindow }
                .first
            guard var top = window?.rootViewController else { return }
            while let presented = top.presentedViewController {
                top = presented
            }
            let alert = UIAlertController(
                title: String(localized: "crash_report_title"),
                message: String(report.prefix(1500)),
                preferredStyle: .alert
            )
            alert.addAction(UIAlertAction(title: String(localized: "crash_report_copy"), style: .default) { _ in
                UIPasteboard.general.string = report
            })
            alert.addAction(UIAlertAction(title: String(localized: "crash_report_close"), style: .cancel))
            top.present(alert, animated: true)
        }
    }
}
