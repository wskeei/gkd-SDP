#!/usr/bin/env python3
"""Compare Android UI structures locally and suggest SwipeGap selector candidates."""

import argparse
import json
import re
import subprocess
import sys
import xml.etree.ElementTree as ET


class CaptureError(Exception):
    pass


def activity(adb, package):
    dump = adb("shell", "dumpsys", "activity", "activities").decode(errors="replace")
    for line in dump.splitlines():
        if not re.search(r"(?:topResumedActivity|mResumedActivity|ResumedActivity)\s*[:=]", line):
            continue
        entry = re.search(r"\s([\w.]+)/([\w.$]+)(?:\s|})", line)
        if not entry:
            continue
        if entry[1] != package:
            break
        return package + entry[2] if entry[2].startswith(".") else entry[2]
    raise CaptureError("当前前台应用不匹配，或无法确认 Activity。")


def inspect_tree(raw, package, name, labels):
    # uiautomator may append a status line after the XML.
    try:
        body, closing, _ = raw.partition(b"</hierarchy>")
        tree = ET.fromstring(body + closing)
    except ET.ParseError:
        raise CaptureError("未获取到完整控件树，请等页面稳定后重试。") from None
    matches = set()
    controls = []
    count = 0
    for node in tree.iter("node"):
        if node.get("package") != package or node.get("password") == "true":
            continue
        count += 1
        kind = node.get("class", "").split(".")[-1]
        resource = node.get("resource-id", "")
        if re.fullmatch(r"[A-Za-z_]\w*", kind, re.ASCII) and re.fullmatch(
            r"[A-Za-z_][\w.]*:id/[A-Za-z_]\w*", resource, re.ASCII
        ):
            matches.add(f'{kind}[id="{resource}"][visibleToUser=true]')
        if node.get("clickable") != "true":
            continue
        for label in labels:
            if label not in (node.get("text"), node.get("content-desc")):
                continue
            bounds = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds", ""))
            if bounds:
                x, y, right, bottom = map(int, bounds.groups())
                if right > x and bottom > y:
                    controls.append(dict(label=label, selected=node.get("selected") == "true",
                                         center=[(x + right) // 2, (y + bottom) // 2]))
    if not count:
        raise CaptureError("控件树中没有目标应用的节点。")
    return dict(activity=name, nodes=count, controls=controls, selectors=sorted(matches))


def capture(adb, package, labels):
    before = activity(adb, package)
    raw = adb("exec-out", "uiautomator", "dump", "/dev/tty")
    if activity(adb, package) != before:
        raise CaptureError("采集过程中 Activity 改变，请重新采集。")
    return inspect_tree(raw, package, before, labels)


def compare(controls, targets):
    shared = set.intersection(*(set(page["selectors"]) for page in targets))
    for page in controls:
        shared.difference_update(page["selectors"])

    def rank(selector):
        # Prefer structural containers over individual content items.
        return (not selector.startswith(("ViewPager[", "HorizontalScrollView[", "TabWidget[")),
                len(selector), selector)

    return dict(activityIds=sorted({page["activity"] for page in targets}),
                matches=sorted(shared, key=rank)[:8])


def main():
    parser = argparse.ArgumentParser(description="只读对比前台页面，输出候选选择器。")
    parser.add_argument("--package", required=True, help="目标应用包名")
    parser.add_argument("--label", action="append", default=[], help="仅定位指定的公开按钮名称，可重复")
    parser.add_argument("--inspect", action="store_true", help="只检查当前页面")
    parser.add_argument("--targets", type=int, default=2, help="目标页采样次数，默认 2")
    args = parser.parse_args()
    if args.targets < 1:
        parser.error("--targets 至少为 1")

    def adb(*cmd):
        try:
            return subprocess.run(["adb", *cmd], capture_output=True, check=True, timeout=30).stdout
        except (OSError, subprocess.SubprocessError):
            raise CaptureError("ADB 采集失败，请确认已授权单台设备并保持页面稳定。") from None

    def read(prompt):
        if prompt:
            print(prompt + "，按回车采集。", file=sys.stderr, flush=True)
            input()
        page = capture(adb, args.package, args.label)
        summary = {k: page[k] for k in ("activity", "nodes", "controls")}
        print(json.dumps(summary, ensure_ascii=False), file=sys.stderr, flush=True)
        return page

    if args.inspect:
        result = compare([], [read("")])
    else:
        start = read("打开普通页面")
        targets = [read(f"打开目标页面或切换其内容（{i + 1}/{args.targets}）")
                   for i in range(args.targets)]
        end = read("返回普通页面")
        result = compare([start, end], targets)
    print(json.dumps(result, ensure_ascii=False, indent=2))
    if not result["matches"]:
        print("没有稳定的独有控件，请检查 Activity 或增加其他样本。", file=sys.stderr)


if __name__ == "__main__":
    try:
        main()
    except CaptureError as error:
        sys.exit(str(error))
    except (EOFError, KeyboardInterrupt):
        sys.exit("已取消采集。")
