"""Source/resource contract checks only; not Kotlin compilation or Android UI tests."""
import pathlib
import re
import unittest
import xml.etree.ElementTree as ET

ROOT = pathlib.Path(__file__).resolve().parents[4]
MD = ROOT / 'app/src/main/kotlin/io/github/mangi/eta/ui/markdown'


class RichMarkdownPortContract(unittest.TestCase):
    def test_string_references_resolve(self):
        names = set()
        for path in (ROOT / 'app/src/main/res/values').glob('*.xml'):
            names.update(e.attrib.get('name') for e in ET.parse(path).getroot())
        refs = set()
        for path in MD.rglob('*.kt'):
            refs.update(re.findall(r'R\.string\.(\w+)', path.read_text()))
        self.assertEqual(set(), refs - names)

    def test_rich_resources_have_same_keys(self):
        sets = []
        for directory in ('values', 'values-b+zh+Hans', 'values-b+zh+Hant'):
            path = ROOT / 'app/src/main/res' / directory / 'strings_rich_markdown.xml'
            sets.append({e.attrib['name'] for e in ET.parse(path).getroot()})
        self.assertEqual(sets[0], sets[1])
        self.assertEqual(sets[0], sets[2])

    def test_no_material3_or_chat_shell_dependency(self):
        for path in MD.rglob('*.kt'):
            text = path.read_text()
            self.assertNotIn('import androidx.compose.material3.', text, str(path))
            self.assertNotIn('import io.github.mangi.eta.ui.components.chat.', text, str(path))

    def test_closed_invalid_json_retains_code_fallback(self):
        text = (MD / 'MarkdownDocumentBuilder.kt').read_text()
        start = text.index('if (RichBlockParser.isRichJsonFence(language))')
        end = text.index('return MarkdownCode(node.startOffset, language, highlighted)', start)
        section = text[start:end]
        for parser in ('parseChart', 'parseImageGrid', 'parseTaskStatus', 'parseInteractiveUi', 'parseDocumentBlock'):
            self.assertIn(f'{parser}(rawBody)?.let', section)
        self.assertIn('if (!isReallyClosed)', section)

    def test_chat_host_is_scoped_to_real_composer_and_message_id(self):
        components = ROOT / 'app/src/main/kotlin/io/github/mangi/eta/ui/components'
        body = (components / 'AgentChatBody.kt').read_text()
        item = (components / 'ChatMessageItem.kt').read_text()
        self.assertIn('LocalRichMarkdownHost provides richMarkdownHost', body)
        self.assertIn('customComposer.edit', body)
        self.assertIn('LocalMarkdownMessageId provides message.id', item)
        form = (MD / 'rich' / 'EtaInteractiveUiCard.kt').read_text()
        self.assertIn('R.string.rich_ui_local_only', form)
        self.assertIn('if (host == null)', form)
        self.assertIn('host.onSendPrompt(summary)', form)

    def test_mermaid_assets_and_license_present(self):
        assets = ROOT / 'app/src/main/assets'
        for name in ('mermaid/mermaid.min.js', 'mermaid/mermaid_preview.html', 'licenses/mermaid-MIT.txt'):
            self.assertGreater((assets / name).stat().st_size, 100)


if __name__ == '__main__':
    unittest.main()
