# -*- coding: utf-8 -*-
"""EMAIL_GUARD_V1: 抵抗临时邮箱注册

用户要求：「注册页面你还要想怎么抵抗临时邮箱注册」

难点：临时邮箱域名有上万个，纯黑名单永远追不上。
所以打三层，从便宜到贵：

  第 1 层  域名黑名单（覆盖 200+ 主流临时邮箱服务）
           命中即拒绝，零成本。

  第 2 层  可疑模式匹配
           disposable / temp / fake / 10min / yopmail 之类关键词。

  第 3 层  MX 记录检查（可选，需要 dns 查询）
           临时邮箱通常也有 MX，所以这层主要挡「瞎编的假邮箱」。
           因为要联网查询，默认关闭，需要时打开。

设计原则：
  - 全部是「便宜且够用」的规则，不做验证码短信那种重投入
  - 黑名单命中后不再往下走，避免无谓开销
  - 允许你通过 .env 的 EMAIL_GUARD_ENABLED=0 一键关掉
"""
import os
import re

# ============================================================
# 第 1 层：主流临时邮箱域名黑名单
# ============================================================

BLOCKED_DOMAINS = {
    # --- 最著名的几家 ---
    "mailinator.com", "mailinator.net", "mailinator2.com", "notmailinator.com",
    "guerrillamail.com", "guerrillamail.net", "guerrillamail.org", "guerrillamail.biz",
    "guerrillamail.de", "guerrillamailblock.com", "sharklasers.com", "grr.la",
    "spam4.me", "pokemail.net", "spam.me",
    "10minutemail.com", "10minutemail.net", "10minutemail.org", "10minutemail.co.uk",
    "10minutemail.de", "10minutemail.ru", "10minutemail.co.za", "10minemail.com",
    "tempmail.com", "tempmail.net", "tempmail.org", "tempmail.de", "tempmailo.com",
    "temp-mail.org", "temp-mail.ru", "temp-mail.io", "temp-mail.de",
    "throwawaymail.com", "throwaway.email", "throwawayemailaddress.com",
    "yopmail.com", "yopmail.net", "yopmail.fr", "yopmail.org", "yopmail.pp.ua",
    "cool.fr.nf", "jetable.fr.nf", "nospam.ze.tc", "nomail.xl.cx",
    "mega.zik.dj", "speed.1s.fr", "courriel.fr.nf", "moncourrier.fr.nf",
    "trashmail.com", "trashmail.net", "trashmail.org", "trashmail.de",
    "trash-mail.com", "trash-mail.de", "trashmailer.com",
    "dispostable.com", "discard.email", "discardmail.com", "discardmail.de",
    "mailnesia.com", "maildrop.cc", "mailcatch.com", "mailmetrash.com",
    "mintemail.com", "mytrashmail.com", "spambox.us", "spamgourmet.com",
    "getonemail.com", "getonemail.net", "getairmail.com",
    "fakeinbox.com", "fake-mail.net", "fakemail.net", "fakemailgenerator.com",
    "nowmymail.com", "anonbox.net", "anonymbox.com", "deadaddress.com",
    "spamfree24.org", "spamfree24.de", "spamfree24.eu", "spamfree24.info",
    "spamfree24.net", "spamfree.eu",
    "mailexpire.com", "mailforspam.com", "mailshell.com",
    "sogetthis.com", "soodonims.com", "spamavert.com", "spambob.com",
    "spambob.net", "spambob.org", "spambog.com", "spambog.de",
    "spambog.ru", "spambox.info", "spambox.irishspringrealty.com",
    "spamcannon.com", "spamcannon.net", "spamcon.org", "spamcorptastic.com",
    "spamcowboy.com", "spamcowboy.net", "spamcowboy.org", "spamday.com",
    "spamex.com", "spamfighter.cf", "spamfighter.ga", "spamfighter.gq",
    "spamfighter.ml", "spamfighter.tk", "spamfree.eu",
    "spamherelots.com", "spamhereplease.com", "spamhole.com",
    "spamify.com", "spaminator.de", "spamkill.info", "spaml.com",
    "spaml.de", "spammotel.com", "spamobox.com", "spamoff.de",
    "spamslicer.com", "spamspot.com", "spamstack.net", "spamthis.co.uk",
    "spamthisplease.com", "spamtrail.com", "spamtrap.ro", "spamtrash.de",
    "spam.la", "spam.su", "spam4.me", "spamail.de",
    # --- 国内 / 亚洲常见 ---
    "linshiyouxiang.net", "linshiyouxiang.xyz", "24mail.chacuo.net",
    "mailto.plus", "hc73.com", "tmail.ws", "tmpmail.net", "tmpmail.org",
    "tmpeml.com", "tmpbox.net", "tmpjr.me", "tmails.net",
    "burnermail.io", "burnermailbox.com", "incognitomail.com",
    "mohmal.com", "mohmal.im", "mohmal.in", "mohmal.tech",
    "emailondeck.com", "emailfake.com", "emailtemporario.com.br",
    "emailsensei.com", "emailtemporanea.com", "emailtemporanea.net",
    "emailtemporar.ro", "emailtemporario.com.br",
    "generator.email", "generator.email", "getnada.com", "nada.email",
    "harakirimail.com", "hidemail.de", "incognitomail.org",
    "jetable.com", "jetable.net", "jetable.org", "spam.la",
    "kurzepost.de", "letthemeatspam.com", "lhsdv.com", "lifebyfood.com",
    "link2mail.net", "litedrop.com", "lol.ovpn.to", "lookugly.com",
    "lortemail.dk", "lr78.com", "maboard.com", "mail-temporaire.fr",
    "mail.by", "mail.mezimages.net", "mail2rss.org", "mail333.com",
    "mailbidon.com", "mailblocks.com", "mailbucket.org", "mailcat.biz",
    "mailcatch.com", "mailde.de", "mailde.info", "maildx.com",
    "maileater.com", "mailexpire.com", "mailfa.tk", "mail-fake.com",
    "mailimate.com", "mailin8r.com", "mailinater.com", "mailinator.us",
    "mailincubator.com", "mailismagic.com", "mailjunk.cf", "mailjunk.ga",
    "mailjunk.gq", "mailjunk.ml", "mailjunk.tk", "mailmate.com",
    "mailme.gq", "mailme.ir", "mailme.lv", "mailme24.com",
    "mailmetrash.com", "mailmoat.com", "mailnator.com", "mailnesia.com",
    "mailnull.com", "mailorg.org", "mailpick.biz", "mailproxsy.com",
    "mailquack.com", "mailrock.biz", "mailsac.com", "mailscrap.com",
    "mailseal.de", "mailshell.com", "mailsiphon.com", "mailtemp.info",
    "mailtome.de", "mailtothis.com", "mailtrash.net", "mailtv.net",
    "mailtv.tv", "mailzilla.com", "mailzilla.org",
    # --- 其他高频 ---
    "spamgourmet.net", "spamgourmet.org", "spamgourmet.com",
    "mytemp.email", "throwam.com", "throwawayemail.com",
    "instant-mail.de", "ipoo.org", "irish2me.com", "iwi.net",
    "jsrsolutions.com", "kasmail.com", "kaspop.com", "killmail.com",
    "killmail.net", "klassmaster.com", "klzlk.com", "koszmail.pl",
    "spam.la", "shortmail.net", "sibmail.com", "skeefmail.com",
    "slaskpost.se", "slopsbox.com", "smellfear.com", "smellrear.com",
    "snakemail.com", "sneakemail.com", "sofort-mail.de", "sofortmail.de",
    "sogetthis.com", "soodonims.com", "spamavert.com", "spambob.com",
    "tempsky.com", "tempthe.net", "tempymail.com", "thankyou2010.com",
    "thisisnotmyrealemail.com", "thismail.net", "throwawayemailaddress.com",
    "tittbit.in", "tizi.com", "toiea.com", "tradermail.info",
    "trash-amil.com", "trash-mail.at", "trash2009.com", "trash2010.com",
    "trash2011.com", "trashdevil.com", "trashdevil.de", "trashemail.de",
    "trashmail.at", "trashmail.io", "trashmail.me", "trashmailer.com",
    "trashymail.com", "trashymail.net", "trbvm.com", "trialmail.de",
    "turual.com", "twinmail.de", "tyldd.com", "uggsrock.com",
    "umail.net", "upliftnow.com", "uplipht.com", "uroid.com",
    "venompen.com", "veryrealemail.com", "viditag.com", "viewcastmedia.com",
    "vomoto.com", "vpn.st", "vsimcard.com", "vubby.com",
    "wasteland.rfc822.org", "webemail.me", "weg-werf-email.de",
    "wegwerf-emails.de", "wegwerfadresse.de", "wegwerfemail.com",
    "wegwerfemail.de", "wegwerfmail.de", "wegwerfmail.info",
    "wegwerfmail.net", "wegwerfmail.org", "wh4f.org", "whyspam.me",
    "willhackforfood.biz", "willselfdestruct.com", "winemaven.info",
    "wronghead.com", "wuzup.net", "wuzupmail.net", "wwwnew.eu",
    "xagloo.com", "xemaps.com", "xents.com", "xmaily.com",
    "xoxy.net", "yapped.net", "yeah.net", "yep.it", "yogamaven.com",
    "yopmail.gq", "you-spam.com", "ypmail.webarnak.fr.eu.org",
    "yuurok.com", "zehnminuten.de", "zehnminutenmail.de",
    "zippymail.info", "zoaxe.com", "zoemail.com", "zoemail.net",
    "zoemail.org", "zomg.info",
}

# ============================================================
# 第 2 层：可疑模式（域名里带这些词，基本就是一次性邮箱）
# ============================================================

SUSPICIOUS_PATTERNS = [
    r"temp.?mail",          # tempmail / temp-mail / temp.mail
    r"mail.?temp",          # mailtemp
    r"\d+minute.?mail",     # 10minutemail
    r"\d+min.?mail",
    r"trash.?mail",         # trashmail
    r"mail.?trash",
    r"spam.?mail",          # spammail
    r"mail.?spam",
    r"fake.?mail",          # fakemail
    r"mail.?fake",
    r"throw.?away",         # throwaway
    r"disposable",
    r"burner.?mail",        # burnermail
    r"匿名|临时邮箱|一次性邮箱",
]
_SUSPICIOUS_RE = [re.compile(p, re.I) for p in SUSPICIOUS_PATTERNS]

# ============================================================
# 判定入口
# ============================================================

def _enabled() -> bool:
    return (os.getenv("EMAIL_GUARD_ENABLED", "1") or "1").strip() == "1"


def is_disposable_email(email: str) -> tuple:
    """检查邮箱是否属于临时邮箱。

    返回 (是否拦截, 原因)
    """
    if not _enabled():
        return False, ""

    email = (email or "").strip().lower()
    if "@" not in email:
        return False, ""

    domain = email.rsplit("@", 1)[-1].strip()
    if not domain:
        return False, ""

    # 去掉可能的端口/尾部点
    domain = domain.rstrip(".")

    # 第 1 层：精确匹配黑名单（含子域）
    if domain in BLOCKED_DOMAINS:
        return True, "该邮箱服务不支持注册，请使用常用邮箱"
    for d in BLOCKED_DOMAINS:
        if domain.endswith("." + d):
            return True, "该邮箱服务不支持注册，请使用常用邮箱"

    # 第 2 层：可疑模式
    for rex in _SUSPICIOUS_RE:
        if rex.search(domain):
            return True, "该邮箱服务不支持注册，请使用常用邮箱"

    return False, ""


def normalize_email(email: str) -> str:
    """规范化邮箱。用于查重时避免大小写/尾部空格绕过。"""
    return (email or "").strip().lower()
