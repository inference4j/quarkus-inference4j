/*
 * Copyright 2026 the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.quarkiverse.inference4j.langchain4j.runtime;

import java.util.function.Function;

import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import io.github.inference4j.genai.nlp.TextGenerator;
import io.github.inference4j.langchain4j.Inference4jChatModel;
import io.github.inference4j.langchain4j.Inference4jStreamingChatModel;
import io.quarkus.arc.SyntheticCreationalContext;
import io.quarkus.runtime.annotations.Recorder;

/**
 * Isolated recorder for optional {@code inference4j-genai} chat model adapters.
 */
@Recorder
public class Inference4jLangChain4jGenaiRecorder {

    public Function<SyntheticCreationalContext<ChatModel>, ChatModel> chatModelCreator() {
        return ctx -> new Inference4jChatModel(ctx.getInjectedReference(TextGenerator.class));
    }

    public Function<SyntheticCreationalContext<StreamingChatModel>, StreamingChatModel> streamingChatModelCreator() {
        return ctx -> new Inference4jStreamingChatModel(ctx.getInjectedReference(TextGenerator.class));
    }
}
