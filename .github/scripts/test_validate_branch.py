import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import validate_branch as vb  # noqa: E402

REPO = Path(__file__).resolve().parents[2]


class BranchNaming(unittest.TestCase):
    VALID = [
        "feature/v1.1.0/add-pagination-support",
        "feature/v1.2.0/add-i18n-fallback",
        "fix/v1.0.3/api-response-null-handling",
        "fix/v1.0.4/validation-message-error",
        "hotfix/v1.0.5/critical-serialization-fix",
        "breaking/v2.0.0/replace-error-response-contract",
        "refactor/v1.1.0/simplify-exception-handling",
        "chore/v1.0.3/update-maven-plugins",
        "docs/v1.0.2/update-library-documentation",
    ]
    INVALID = {
        "fix/api-response": "Missing version",
        "feature/add-pagination": "Missing version",
        "Fix/v1.1.0/add-pagination": "lowercase",
        "feature/1.1.0/add-pagination": "must start with 'v'",
        "fix/v1.0.3": "Missing description",
        "feature/v1.1.0/Add_Pagination": "kebab-case",
        "feature/v1.1/add-pagination": "Semantic Versioning",
        "wip/v1.1.0/something": "not allowed",
        "feature/v1.1.0/a/b": "Too many",
        "feature/v01.1.0/leading-zero": "Semantic Versioning",
        "feature/v1.1.0/trailing-": "kebab-case",
    }

    def test_valid(self):
        for b in self.VALID:
            with self.subTest(b):
                vb.parse_branch(b)

    def test_invalid(self):
        for b, reason in self.INVALID.items():
            with self.subTest(b):
                with self.assertRaises(vb.ValidationError) as ctx:
                    vb.parse_branch(b)
                self.assertIn(reason, str(ctx.exception))
                self.assertIn("Branch validation failed.", str(ctx.exception))


class MavenConsistency(unittest.TestCase):
    def _repo(self, tmp, root="1.0.2", module="1.0.2", bom="${project.version}"):
        t = Path(tmp)
        ns = 'xmlns="http://maven.apache.org/POM/4.0.0"'
        (t / "pom.xml").write_text(
            f'<project {ns}><groupId>com.velora</groupId><artifactId>r</artifactId>'
            f'<version>{root}</version><modules><module>velora-common-bom</module>'
            f'<module>velora-common-core</module></modules></project>')
        for name in ("velora-common-bom", "velora-common-core"):
            (t / name).mkdir()
        (t / "velora-common-core" / "pom.xml").write_text(
            f'<project {ns}><parent><groupId>com.velora</groupId><artifactId>r</artifactId>'
            f'<version>{module}</version></parent><artifactId>c</artifactId></project>')
        (t / "velora-common-bom" / "pom.xml").write_text(
            f'<project {ns}><parent><groupId>com.velora</groupId><artifactId>r</artifactId>'
            f'<version>{root}</version></parent><artifactId>b</artifactId>'
            f'<dependencyManagement><dependencies><dependency><groupId>com.velora</groupId>'
            f'<artifactId>velora-common-core</artifactId><version>{bom}</version></dependency>'
            f'</dependencies></dependencyManagement></project>')
        return t

    def test_consistent_branch_matches(self):
        with tempfile.TemporaryDirectory() as d:
            r = self._repo(d)
            self.assertIn("OK", vb.check_branch("fix/v1.0.2/x-y", r))

    def test_branch_version_mismatch_fails(self):
        with tempfile.TemporaryDirectory() as d:
            r = self._repo(d)
            with self.assertRaises(vb.ValidationError) as ctx:
                vb.check_branch("fix/v1.0.3/x-y", r)
            self.assertIn("does not match the Maven release version 1.0.2", str(ctx.exception))

    def test_docs_branch_may_differ(self):
        with tempfile.TemporaryDirectory() as d:
            r = self._repo(d)
            self.assertIn("documentation-only", vb.check_branch("docs/v1.0.9/update-readme", r))

    def test_module_parent_mismatch_fails(self):
        with tempfile.TemporaryDirectory() as d:
            r = self._repo(d, module="1.0.1")
            with self.assertRaises(vb.ValidationError):
                vb.check_versions(r)

    def test_bom_wrong_version_fails(self):
        with tempfile.TemporaryDirectory() as d:
            r = self._repo(d, bom="0.9.0")
            with self.assertRaises(vb.ValidationError):
                vb.check_versions(r)

    def test_snapshot_fails(self):
        with tempfile.TemporaryDirectory() as d:
            r = self._repo(d, root="1.0.3-SNAPSHOT", module="1.0.3-SNAPSHOT")
            with self.assertRaises(vb.ValidationError):
                vb.check_versions(r)

    def test_real_repository_is_consistent(self):
        vb.check_versions(REPO)


if __name__ == "__main__":
    unittest.main()
