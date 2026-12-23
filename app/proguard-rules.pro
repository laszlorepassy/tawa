# The libraries bring the rules they need, with one exception. The code scanner's libraries create their parts
# by name, and their own rule does not keep the constructors: without them, opening the scanner crashes.
-keep class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }

# The app needs no other: every JSON serializer is named in the code, and the workers and the generated database
# class are kept by androidx.
