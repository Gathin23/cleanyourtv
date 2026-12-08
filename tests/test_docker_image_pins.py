"""tools/docker/Dockerfile builds from bytes it names: the base image by digest, the command-line tools by SHA-256.

`FROM eclipse-temurin:17-jdk` took whatever that tag pointed at on the day of the first build, and the
command-line tools zip came from dl.google.com with nothing checked but curl's exit status. Two readers who
built the image a month apart built different toolchains, and a zip that was cut short or swapped in transit
was unpacked and run as sdkmanager.

What is pinned here, as source (no docker on CI's test job):

  * FROM names the tag it was taken from and the image index digest: `<image>:<tag>@sha256:<64 hex>`;
  * the zip's SHA-256 is an ARG beside its version, and `sha256sum -c` checks the download before unzip reads
    it, in the same RUN, so a mismatch stops the build.

Run from the repository root: python3 -m unittest discover -s tests -v
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DOCKERFILE = ROOT / "tools" / "docker" / "Dockerfile"

FROM = re.compile(r"^FROM\s+(?P<image>[^\s:@]+):(?P<tag>[-.\w]+)@sha256:(?P<digest>[0-9a-f]{64})\s*$", re.M)
ARG = re.compile(r"^ARG\s+(?P<name>\w+)=(?P<value>\S+)\s*$", re.M)


class DockerImagePinTest(unittest.TestCase):
    def setUp(self):
        self.text = DOCKERFILE.read_text(encoding="utf-8")
        self.args = {match.group("name"): match.group("value") for match in ARG.finditer(self.text)}

    def test_the_base_image_is_pinned_by_digest_and_keeps_its_tag(self):
        froms = re.findall(r"^FROM\s.*$", self.text, re.M)
        self.assertEqual(1, len(froms), froms)
        self.assertRegex(froms[0], FROM,
                         "tools/docker/Dockerfile builds from a tag, which moves: pin it as <tag>@sha256:<digest>")

    def test_the_command_line_tools_zip_has_a_sha256(self):
        self.assertIn("CMDLINE_TOOLS_VERSION", self.args)
        self.assertRegex(self.args.get("CMDLINE_TOOLS_SHA256", ""), r"^[0-9a-f]{64}$",
                         "tools/docker/Dockerfile names no SHA-256 for the command-line tools zip")

    def test_the_zip_is_checked_before_it_is_unpacked(self):
        download = re.search(r"^RUN [^\n]*(?:\\\n[^\n]*)*cmdline-tools\.zip[^\n]*(?:\\\n[^\n]*)*", self.text, re.M)
        self.assertIsNotNone(download, "tools/docker/Dockerfile no longer downloads the command-line tools zip")
        step = download.group(0)
        check = step.find('echo "${CMDLINE_TOOLS_SHA256}  /tmp/cmdline-tools.zip" | sha256sum -c -')
        self.assertGreater(check, 0, "the zip is unpacked without its SHA-256 being checked")
        self.assertLess(check, step.find("unzip "), "the zip is unpacked before its SHA-256 is checked")


if __name__ == "__main__":
    unittest.main()
