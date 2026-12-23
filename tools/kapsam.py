#!/usr/bin/env python3
"""V26: JaCoCo CSV/XML raporlarından modül ve sınıf özetleri; --kacan <Sınıf> ile kaçan satırları listeler."""
import csv, glob, sys, xml.etree.ElementTree as ET

def summary(top=8):
    out = []
    for f in sorted(glob.glob('*/build/reports/jacoco/test/jacocoTestReport.csv')):
        rows = list(csv.DictReader(open(f)))
        agg = {}
        for r in rows:
            k = r['PACKAGE'].replace('com.apkrontgen.', '') + '.' + r['CLASS'].split('.')[0].split('$')[0]
            a = agg.setdefault(k, [0, 0, 0, 0])
            a[0] += int(r['LINE_MISSED']); a[1] += int(r['LINE_COVERED']); a[2] += int(r['BRANCH_MISSED']); a[3] += int(r['BRANCH_COVERED'])
        lm = sum(a[0] for a in agg.values()); lc = sum(a[1] for a in agg.values())
        bm = sum(a[2] for a in agg.values()); bc = sum(a[3] for a in agg.values())
        out.append(f"| {f.split('/')[0]} | %{100*lc/max(lm+lc,1):.1f} ({lc}/{lm+lc}) | %{100*bc/max(bm+bc,1):.1f} ({bc}/{bm+bc}) |")
        if top:
            for k, a in sorted(agg.items(), key=lambda x: -x[1][0])[:top]:
                if a[0]: out.append(f"|   {k} | kaçan satır {a[0]} | kaçan dal {a[2]} |")
    return "| Modül | Satır | Dal |\n|---|---|---|\n" + "\n".join(out)

def missed(cls):
    for f in glob.glob('*/build/reports/jacoco/test/jacocoTestReport.xml'):
        root = ET.parse(f).getroot()
        for pkg in root.iter('package'):
            for sf in pkg.iter('sourcefile'):
                if sf.get('name').removesuffix('.kt') == cls:
                    ls = [l for l in sf.iter('line') if int(l.get('mi')) > 0 or int(l.get('mb')) > 0]
                    print(pkg.get('name') + '/' + sf.get('name') + ': ' + ' '.join(f"{l.get('nr')}{'b' if int(l.get('mb')) else ''}" for l in ls))

if __name__ == '__main__':
    if len(sys.argv) > 2 and sys.argv[1] == '--kacan':
        for c in sys.argv[2:]: missed(c)
    else:
        print(summary(0 if '--kisa' in sys.argv else 8))
