import unittest
from unittest.mock import patch
from gopaluh.news import collect

class Response:
    def __init__(self, data): self.data = data
    def __enter__(self): return self
    def __exit__(self, *args): pass
    def read(self, _): return self.data

class NewsTests(unittest.TestCase):
    @patch("gopaluh.news.urllib.request.urlopen")
    def test_collect_deduplicates_feed_urls(self, open_url):
        xml = b'<rss><channel><item><title>AI release</title><link>https://example.com/story</link><description>Details</description><pubDate>Thu, 31 Dec 2026 08:00:00 GMT</pubDate></item></channel></rss>'
        open_url.return_value = Response(xml)
        items = collect({"one":"https://feed/one", "two":"https://feed/two"})
        self.assertEqual(len(items), 1)
        self.assertEqual(items[0]["title"], "AI release")

if __name__ == "__main__": unittest.main()
