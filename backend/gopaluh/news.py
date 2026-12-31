"""Free RSS collection with URL deduplication and age filtering."""
from __future__ import annotations
import re
import urllib.request
import xml.etree.ElementTree as ET
from datetime import datetime, timezone, timedelta
from email.utils import parsedate_to_datetime
from html import unescape

FEEDS = {
    "OpenAI": "https://openai.com/news/rss.xml",
    "Hugging Face": "https://huggingface.co/blog/feed.xml",
    "Google AI": "https://blog.research.google/feeds/posts/default?alt=rss",
    "GitHub Blog": "https://github.blog/tag/ai/feed/",
}

def collect(feeds: dict[str, str] | None = None, max_age_days: int = 10) -> list[dict[str, str | None]]:
    cutoff = datetime.now(timezone.utc) - timedelta(days=max_age_days)
    results = []
    for source, url in (feeds or FEEDS).items():
        req = urllib.request.Request(url, headers={"User-Agent":"GOPALUH/0.1 (RSS reader)"})
        with urllib.request.urlopen(req, timeout=8) as response: body = response.read(1_500_000)
        root = ET.fromstring(body)
        entries = root.findall(".//item") or root.findall(".//{*}entry")
        for entry in entries:
            def value(*names):
                for name in names:
                    node = entry.find(name)
                    if node is None: node = entry.find("{*}" + name)
                    if node is not None:
                        if node.text: return unescape(node.text.strip())
                        href = node.attrib.get("href")
                        if href: return href
                return ""
            title, link = value("title"), value("link")
            if not title or not link: continue
            date_raw = value("pubDate", "published", "updated", "date")
            published = None
            if date_raw:
                try:
                    published = parsedate_to_datetime(date_raw) if "," in date_raw else datetime.fromisoformat(date_raw.replace("Z", "+00:00"))
                    if published.tzinfo is None: published = published.replace(tzinfo=timezone.utc)
                    if published < cutoff: continue
                    published = published.astimezone(timezone.utc).isoformat()
                except (ValueError, TypeError, OverflowError): published = None
            summary = re.sub(r"\s+", " ", re.sub(r"<[^>]*>", " ", value("description", "summary", "content"))).strip()[:1200]
            results.append({"title":title,"summary":summary,"source":source,"url":link,"published_at":published})
    seen = set(); unique = []
    for item in sorted(results,key=lambda x: x.get("published_at") or "",reverse=True):
        key = item["url"].split("?")[0].rstrip("/").lower()
        if key not in seen: seen.add(key); unique.append(item)
    return unique
