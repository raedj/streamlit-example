# The benchmark build keeps the release shrinking but not the renaming, so the baseline profile it records names
# the real classes; R8 maps that profile onto the renamed classes of a release build (ENG-19).
-dontobfuscate
