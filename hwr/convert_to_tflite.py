import tensorflow as tf

from dataset import IMAGE_SIZE


MODEL_FILE = 'model.h5'
# Read by LetterClassifier in the app. The app only has the ops that this model uses, run
# litert/Dockerfile again when they change.
TFLITE_MODEL_FILE = '../app/src/main/assets/letters.tflite'

model = tf.keras.models.load_model(MODEL_FILE)
model.summary()

# The app classifies one letter at a time, a fixed batch size keeps the model simple.
predict = tf.function(lambda x: model(x, training=False)).get_concrete_function(
    tf.TensorSpec((1, IMAGE_SIZE, IMAGE_SIZE, 1), tf.float32, name='input')
)

converter = tf.lite.TFLiteConverter.from_concrete_functions([predict], model)
# Half the size, with the same accuracy.
converter.optimizations = [tf.lite.Optimize.DEFAULT]
converter.target_spec.supported_types = [tf.float16]

tflite_model = converter.convert()

with open(TFLITE_MODEL_FILE, 'wb') as f:
    f.write(tflite_model)
