# Remove qualquer log do binário de release: nada de dados de traço ou do aparelho no logcat.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
    public static int e(...);
    public static int wtf(...);
}

# Sem reflexão no app: o R8 pode ofuscar e otimizar tudo.
-repackageclasses ''
-allowaccessmodification
