# -*- coding: utf-8 -*-
"""MAIL_TEMPLATE_V2: 白紫科技风验证码邮件

用户要求：「还有邮箱验证码样式」→ 指的是发到邮箱里的那封邮件。

改造前：简陋的蓝白模板（#3F7FF0），纯文字，无品牌感。
改造后：
  - 白紫配色（#8B5CF6 主紫），和小德社区 App 品牌一致
  - 深色头部条 + 品牌字标
  - 验证码用「独立数字格」展示，一眼看清，方便对着输入
  - 底部加安全提示 + 品牌页脚
  - 全部内联样式 + table 布局（邮件客户端兼容性最好的写法）
  - 不依赖外部图片（很多邮箱默认屏蔽图片）

兼容性说明：
  Gmail / QQ邮箱 / 163 / Outlook 对 <style> 标签和 flex 支持不一，
  所以全部用内联 style + table 布局，最稳。
"""

PURPLE = "#8B5CF6"
PURPLE_DEEP = "#6D28D9"
PURPLE_LIGHT = "#C4B5FD"
BG = "#F7F5FF"
CARD = "#FFFFFF"
TEXT = "#1F2937"
TEXT_SUB = "#6B7280"
TEXT_MUTED = "#9CA3AF"

ACTION_TITLES = {
    "register": "注册账号",
    "reset": "重置密码",
    "bind": "换绑邮箱",
    "login": "登录验证",
}


def _code_boxes(code: str) -> str:
    """把 6 位验证码渲染成独立数字格（邮件里最清晰的形式）。"""
    cells = []
    for ch in code:
        cells.append(
            '<td style="padding:0 5px;">'
            '<div style="width:44px;height:56px;line-height:56px;'
            'background:#FFFFFF;border:1.5px solid ' + PURPLE_LIGHT + ';'
            'border-radius:12px;text-align:center;'
            'font-size:26px;font-weight:700;color:' + PURPLE_DEEP + ';'
            'font-family:-apple-system,BlinkMacSystemFont,\'Segoe UI\',Roboto,Helvetica,Arial,sans-serif;'
            'letter-spacing:0;">'
            + ch +
            '</div></td>'
        )
    return (
        '<table role="presentation" cellpadding="0" cellspacing="0" border="0" '
        'align="center" style="margin:0 auto;"><tr>'
        + "".join(cells) +
        '</tr></table>'
    )


def _template(code: str, purpose: str) -> str:
    """生成白紫科技风的验证码邮件 HTML。"""
    action = ACTION_TITLES.get(purpose, "身份验证")

    return '''<!DOCTYPE html>
<html lang="zh-CN">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>小德社区 · 验证码</title>
</head>
<body style="margin:0;padding:0;background:''' + BG + ''';">
<table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0"
       style="background:''' + BG + ''';padding:32px 12px;">
<tr><td align="center">

  <!-- 主卡片 -->
  <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0"
         style="max-width:480px;background:''' + CARD + ''';border-radius:20px;
                border:1px solid #EDE9FE;overflow:hidden;">

    <!-- 顶部紫色条 -->
    <tr><td style="height:6px;background:linear-gradient(90deg,''' + PURPLE + ''',''' + PURPLE_LIGHT + ''');font-size:0;line-height:0;">&nbsp;</td></tr>

    <!-- 品牌区 -->
    <tr><td style="padding:28px 32px 0 32px;">
      <table role="presentation" cellpadding="0" cellspacing="0" border="0">
        <tr>
          <td style="width:36px;height:36px;background:''' + PURPLE + ''';
                     border-radius:11px;text-align:center;line-height:36px;
                     font-size:18px;color:#FFFFFF;font-weight:700;">德</td>
          <td style="padding-left:11px;">
            <div style="font-size:16px;font-weight:700;color:''' + TEXT + ''';
                        font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Helvetica,Arial,sans-serif;">
              小德社区
            </div>
            <div style="font-size:11px;color:''' + TEXT_MUTED + ''';padding-top:2px;">
              你的每一次表达都值得被看见
            </div>
          </td>
        </tr>
      </table>
    </td></tr>

    <!-- 标题 -->
    <tr><td style="padding:26px 32px 0 32px;">
      <div style="font-size:20px;font-weight:700;color:''' + TEXT + ''';
                  font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Helvetica,Arial,sans-serif;">
        ''' + action + '''验证
      </div>
      <div style="font-size:13px;color:''' + TEXT_SUB + ''';padding-top:8px;line-height:1.7;">
        你正在进行「''' + action + '''」操作，请在页面中输入下面的验证码完成验证。
      </div>
    </td></tr>

    <!-- 验证码区 -->
    <tr><td style="padding:24px 20px 0 20px;">
      <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0"
             style="background:#FAF8FF;border:1px solid #EDE9FE;border-radius:16px;">
        <tr><td align="center" style="padding:24px 12px;">
          <div style="font-size:11px;color:''' + TEXT_MUTED + ''';
                      letter-spacing:2px;padding-bottom:14px;">验证码</div>
          ''' + _code_boxes(code) + '''
          <div style="font-size:12px;color:''' + TEXT_MUTED + ''';padding-top:16px;">
            10 分钟内有效
          </div>
        </td></tr>
      </table>
    </td></tr>

    <!-- 提示 -->
    <tr><td style="padding:20px 32px 0 32px;">
      <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0"
             style="background:#FFFBF0;border-left:3px solid #F59E0B;border-radius:6px;">
        <tr><td style="padding:12px 14px;font-size:12px;color:#92400E;line-height:1.7;">
          如果这不是你本人的操作，请忽略本邮件，你的账号不会有任何变化。<br>
          小德社区工作人员<b>永远不会</b>向你索要验证码。
        </td></tr>
      </table>
    </td></tr>

    <!-- 底部 -->
    <tr><td style="padding:26px 32px 30px 32px;">
      <div style="border-top:1px solid #F3F4F6;padding-top:18px;
                  font-size:11px;color:''' + TEXT_MUTED + ''';line-height:1.9;text-align:center;">
        此邮件由系统自动发送，请勿直接回复<br>
        <a href="https://example.com" style="color:''' + PURPLE + ''';text-decoration:none;">小德社区</a>
        · 让老社区的朋友回来有回家的感觉
      </div>
    </td></tr>

  </table>

  <!-- 卡片下方留白 -->
  <div style="height:20px;font-size:0;line-height:0;">&nbsp;</div>
  <div style="font-size:10px;color:#C7C3D6;font-family:-apple-system,BlinkMacSystemFont,sans-serif;">
    小德社区 · example.com
  </div>

</td></tr>
</table>
</body>
</html>'''


def _plain_fallback(code: str, purpose: str) -> str:
    """纯文本兜底：有些邮箱客户端只显示纯文本。"""
    action = ACTION_TITLES.get(purpose, "身份验证")
    return (
        "小德社区\n"
        "========\n\n"
        "%s验证\n\n"
        "你的验证码：%s\n\n"
        "10 分钟内有效。\n\n"
        "如果这不是你本人的操作，请忽略本邮件。\n"
        "小德社区工作人员永远不会向你索要验证码。\n\n"
        "-- \n小德社区 · https://example.com\n"
    ) % (action, code)