import pathlib
import re
import unittest

APP = pathlib.Path(__file__).resolve().parents[1] / 'TMessagesProj_App/src/main'
RULE = re.compile(r'^(?:[HSP]{1,3}L[\w/$*]+;->\*\*\(\*\*\)\*\*|L[\w/$*]+;)$')


class BaselineProfileTest(unittest.TestCase):
    def setUp(self):
        text = (APP / 'baseline-prof.txt').read_text(encoding='utf-8')
        self.rules = [line for line in text.splitlines() if line and not line.startswith('#')]

    def test_every_rule_is_well_formed(self):
        for rule in self.rules:
            self.assertRegex(rule, RULE, rule)

    def test_open_close_paths_are_covered_with_nested_classes(self):
        for cls in ('org/telegram/ui/ChatActivity', 'org/telegram/ui/PhotoViewer',
                    'org/telegram/ui/ActionBar/ActionBarLayout', 'org/telegram/ui/Cells/ChatMessageCell'):
            self.assertIn(f'HPL{cls};->**(**)**', self.rules)
            self.assertIn(f'HPL{cls}$**;->**(**)**', self.rules)

    def test_glass_packages_are_covered(self):
        self.assertIn('HPLorg/telegram/utils/glass/**;->**(**)**', self.rules)
        self.assertIn('HPLorg/telegram/ui/Components/blur3/**;->**(**)**', self.rules)

    def test_rules_target_existing_classes(self):
        sources = pathlib.Path(__file__).resolve().parents[1] / 'TMessagesProj/src/main/java'
        for rule in self.rules:
            match = re.match(r'^HPL([\w/]+);->', rule)
            if match and '*' not in match.group(1):
                self.assertTrue((sources / (match.group(1) + '.java')).exists(), rule)


if __name__ == '__main__':
    unittest.main()
