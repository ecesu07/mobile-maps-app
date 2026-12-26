# Release derlemesinde R8 açıktır. Room, Glide, Maps ve Material kendi kurallarını getirir.
# Ekranlar nav_graph.xml'de adıyla geçer; adları ve boş kurucuları korunmalı.
-keep class * extends androidx.fragment.app.Fragment { <init>(); }
# Hata raporlarında satır numaraları okunabilsin
-keepattributes SourceFile,LineNumberTable
