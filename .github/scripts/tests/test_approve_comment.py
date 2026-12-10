import importlib.util
import unittest
from pathlib import Path

SCRIPTS = Path(__file__).resolve().parent.parent
spec = importlib.util.spec_from_file_location("approve_comment", SCRIPTS / "approve-comment.py")
approve_comment = importlib.util.module_from_spec(spec)
spec.loader.exec_module(approve_comment)


class ApproveCommentTests(unittest.TestCase):
    def check(self, body, login="southfox", association="OWNER", is_pull_request=True):
        return approve_comment.should_approve(body, login, association, "southfox", is_pull_request)

    def test_accepts_the_commands(self):
        for body in ["/approve", " /Approve \n", "👍", "👍🏽", "👍️", ":+1:", ":thumbsup:"]:
            self.assertTrue(self.check(body), body)

    def test_rejects_other_text(self):
        for body in ["", "approve", "/approve please", "👍👍", "looks good 👍", "/approved", "LGTM"]:
            self.assertFalse(self.check(body), body)

    def test_only_the_owner_can_approve(self):
        self.assertFalse(self.check("/approve", login="someone", association="COLLABORATOR"))
        self.assertFalse(self.check("/approve", login="someone", association="OWNER"))
        self.assertFalse(self.check("/approve", association="CONTRIBUTOR"))

    def test_only_on_pull_requests(self):
        self.assertFalse(self.check("/approve", is_pull_request=False))


if __name__ == "__main__":
    unittest.main()
