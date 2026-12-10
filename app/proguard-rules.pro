# Keep the vendored two-phase solver intact (reflection is not used, but avoids
# accidental stripping if minification is enabled later).
-keep class cs.min2phase.** { *; }
