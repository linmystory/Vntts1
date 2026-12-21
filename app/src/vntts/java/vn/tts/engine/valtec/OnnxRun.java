package vn.tts.engine.valtec;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OnnxTensorLike;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;
import java.util.HashMap;
import java.util.Map;

/** Cầu nối Java: tránh vướng kiểu generic khi Kotlin gọi OrtSession.run. */
final class OnnxRun {
    private OnnxRun() {}

    static OrtSession.Result run(OrtSession session, Map<String, OnnxTensor> inputs) throws OrtException {
        Map<String, OnnxTensorLike> map = new HashMap<>();
        for (Map.Entry<String, OnnxTensor> e : inputs.entrySet()) {
            map.put(e.getKey(), e.getValue());
        }
        return session.run(map);
    }
}
