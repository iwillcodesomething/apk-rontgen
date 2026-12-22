# APK'ye dosya ekler: addzip.py <apk> <zip-içi-ad> <dosya> ...  (yalnızca derleme betiği için)
import sys, zipfile
apk = sys.argv[1]
pairs = sys.argv[2:]
with zipfile.ZipFile(apk, "a", compression=zipfile.ZIP_DEFLATED) as z:
    for i in range(0, len(pairs), 2):
        z.write(pairs[i + 1], pairs[i])
