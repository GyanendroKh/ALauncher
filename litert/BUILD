load("//tflite:build_def.bzl", "gen_selected_ops", "tflite_jni_binary")

# Registers only the ops that are used by the model.
gen_selected_ops(
    name = "selected_ops",
    model = ["letters.tflite"],
)

tflite_jni_binary(
    name = "libletters.so",
    srcs = [
        "letters_jni.cc",
        ":selected_ops",
    ],
    deps = [
        "//tflite:framework_stable",
        "//tflite:mutable_op_resolver",
        "//tflite/kernels:builtin_ops",
    ],
)
