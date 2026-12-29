import javax.tools.ToolProvider;

/** Compiler entry point for JDK installations without a javac launcher. */
class Compile {
    public static void main(String[] args) {
        System.exit(ToolProvider.getSystemJavaCompiler().run(null,null,null,args));
    }
}
