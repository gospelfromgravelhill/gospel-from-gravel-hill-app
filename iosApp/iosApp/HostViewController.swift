// The Gospel from Gravel Hill - holds the shared screens and sets the status bar colour.
// Built and maintained by From Gravel Hill Enterprises - https://fromgravelhill.ca/

import UIKit

final class HostViewController: UIViewController {

    private let content: UIViewController

    /// Light icons while a dark photo or the dark theme is behind the status bar.
    var lightIcons = false {
        didSet {
            if oldValue != lightIcons { setNeedsStatusBarAppearanceUpdate() }
        }
    }

    init(content: UIViewController) {
        self.content = content
        super.init(nibName: nil, bundle: nil)
    }

    required init?(coder: NSCoder) {
        fatalError("Not used")
    }

    override func viewDidLoad() {
        super.viewDidLoad()
        addChild(content)
        content.view.frame = view.bounds
        content.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        view.addSubview(content.view)
        content.didMove(toParent: self)
    }

    override var preferredStatusBarStyle: UIStatusBarStyle {
        lightIcons ? .lightContent : .darkContent
    }

    override var childForStatusBarStyle: UIViewController? {
        nil
    }

    /// The view controller that a share sheet or Safari page should open over.
    var topMost: UIViewController {
        var top: UIViewController = self
        while let next = top.presentedViewController, !next.isBeingDismissed {
            top = next
        }
        return top
    }
}
