// The native side of LetterClassifier.kt.

#include <jni.h>

#include <memory>

#include "tflite/interpreter.h"
#include "tflite/interpreter_builder.h"
#include "tflite/model_builder.h"
#include "tflite/mutable_op_resolver.h"

// Generated from the model by gen_selected_ops.
void RegisterSelectedOps(::tflite::MutableOpResolver* resolver);

namespace {

struct Classifier {
  // Keeps the memory of the model alive.
  jobject buffer = nullptr;
  std::unique_ptr<tflite::FlatBufferModel> model;
  std::unique_ptr<tflite::Interpreter> interpreter;
};

bool IsFloat(const TfLiteTensor* tensor) {
  return tensor != nullptr && tensor->type == kTfLiteFloat32;
}

}  // namespace

// Returns 0 when the model can't be loaded.
extern "C" JNIEXPORT jlong JNICALL
Java_com_gyanendrokh_alauncher_recognition_LetterClassifier_nativeCreate(
    JNIEnv* env, jclass, jobject buffer) {
  const auto* data = static_cast<const char*>(env->GetDirectBufferAddress(buffer));
  if (data == nullptr) return 0;

  auto classifier = std::make_unique<Classifier>();
  classifier->model =
      tflite::FlatBufferModel::BuildFromBuffer(data, env->GetDirectBufferCapacity(buffer));
  if (classifier->model == nullptr) return 0;

  tflite::MutableOpResolver resolver;
  RegisterSelectedOps(&resolver);
  tflite::InterpreterBuilder builder(*classifier->model, resolver);
  if (builder.SetNumThreads(1) != kTfLiteOk || builder(&classifier->interpreter) != kTfLiteOk ||
      classifier->interpreter->AllocateTensors() != kTfLiteOk ||
      !IsFloat(classifier->interpreter->input_tensor(0)) ||
      !IsFloat(classifier->interpreter->output_tensor(0))) {
    return 0;
  }

  classifier->buffer = env->NewGlobalRef(buffer);
  if (classifier->buffer == nullptr) return 0;
  return reinterpret_cast<jlong>(classifier.release());
}

// Returns null when the model fails to run, or the image has the wrong size.
extern "C" JNIEXPORT jfloatArray JNICALL
Java_com_gyanendrokh_alauncher_recognition_LetterClassifier_nativeClassify(
    JNIEnv* env, jclass, jlong handle, jfloatArray image) {
  tflite::Interpreter& interpreter = *reinterpret_cast<Classifier*>(handle)->interpreter;

  const TfLiteTensor* input = interpreter.input_tensor(0);
  const jsize input_size = env->GetArrayLength(image);
  if (input_size * sizeof(float) != input->bytes) return nullptr;

  env->GetFloatArrayRegion(image, 0, input_size, input->data.f);
  if (interpreter.Invoke() != kTfLiteOk) return nullptr;

  const TfLiteTensor* output = interpreter.output_tensor(0);
  const jsize output_size = static_cast<jsize>(output->bytes / sizeof(float));
  jfloatArray probabilities = env->NewFloatArray(output_size);
  if (probabilities != nullptr) {
    env->SetFloatArrayRegion(probabilities, 0, output_size, output->data.f);
  }
  return probabilities;
}

extern "C" JNIEXPORT void JNICALL
Java_com_gyanendrokh_alauncher_recognition_LetterClassifier_nativeClose(
    JNIEnv* env, jclass, jlong handle) {
  auto* classifier = reinterpret_cast<Classifier*>(handle);
  jobject buffer = classifier->buffer;
  delete classifier;
  env->DeleteGlobalRef(buffer);
}
