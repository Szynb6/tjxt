package com.tianji.aigc.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.tianji.aigc.config.PromptProperties;
import com.tianji.aigc.config.ToolResultHolder;
import com.tianji.aigc.constants.Constant;
import com.tianji.aigc.enums.ChatEventTypeEnum;
import com.tianji.aigc.service.ChatService;
import com.tianji.aigc.service.ChatSessionService;
import com.tianji.aigc.vo.ChatEventVO;
import com.tianji.common.utils.UserContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "tj.ai", name = "chat-type", havingValue = "ENHANCE")
public class ChatServiceImpl implements ChatService {

    private final ChatMemory chatMemory;

    private final ChatClient chatClient;

    private final PromptProperties promptProperties;

    private final StringRedisTemplate stringRedisTemplate;

    // Redis Hash: "GENERATE_STATUS", field=sessionId, value="true"（正在生成）/ 不存在（已停止）
    private static final String GENERATE_STATUS_KEY = "GENERATE_STATUS";

    private static final ChatEventVO STOP_EVENT = ChatEventVO.builder().eventType(ChatEventTypeEnum.STOP.getValue()).build();

    private final ChatSessionService chatSessionService;

    @Override
    public Flux<ChatEventVO> chat(String question, String sessionId) {
        // 生成对话ID（用户ID_会话ID），大模型通过这个ID记住多轮对话上下文
        var conversationId = ChatService.getConversationId(sessionId);

        var outputBuilder = new StringBuilder();

        var hashOps = this.stringRedisTemplate.boundHashOps(GENERATE_STATUS_KEY);

        // 获取用户id
        var userId = UserContext.getUser();

        // 生成请求id
        var requestId = IdUtil.fastSimpleUUID();

        // 异步更新会话信息
        this.chatSessionService.update(sessionId, question, userId);

        return this.chatClient.prompt()
                .system(promptSystem -> promptSystem
                        .text(this.promptProperties.getText().get()) // 系统提示语（从Nacos动态加载）
                        .param("now", DateUtil.now())               // 传入当前时间，提示语中的 {now} 占位符会被替换
                )
                .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, conversationId)) // 绑定对话ID，实现多轮对话记忆
                .toolContext(Map.of(Constant.REQUEST_ID, requestId, Constant.USER_ID, userId)) //通过工具上下文传递参数
                .user(question)      // 用户的问题
                .stream()            // 开启流式输出：大模型每产出一个token，Flux就往下游推送一次
                .chatResponse()      // 返回 Flux<ChatResponse>
                .doFirst(() -> hashOps.put(sessionId, "true")) // 大模型开始输出第一个字时，标记该会话为"生成中"
                .doOnError(throwable -> hashOps.delete(sessionId))  // 出现异常（如大模型超时），清除标记
                .doOnCancel(() -> {
                    // 当输出被取消时，保存输出的内容到历史记录中
                    this.saveStopHistoryRecord(conversationId, outputBuilder.toString());
                })
                .doOnComplete(() -> hashOps.delete(sessionId))      // 大模型输出完毕，清除标记
                // takeWhile：每产出一个token就检查一次，该会话是否还应继续
                // 如果用户调用了 /chat/stop 接口，GENERATE_STATUS中该sessionId被移除 → 返回false → Flux中断
                .takeWhile(response -> {
                    return hashOps.get(sessionId) != null;
                        }
                )
                // 将大模型的原始响应转换为前端认识的ChatEventVO格式
                .map(chatResponse -> {
                    // 对于响应结果进行处理，如果是最后一条数据，就把此次消息id放到内存中
                    // 主要用于存储消息数据到 redis中，可以根据消息di获取的请求id，再通过请求id就可以获取到参数列表了
                    // 从而解决，在历史聊天记录中没有外参数的问题
                    var finishReason = chatResponse.getResult().getMetadata().getFinishReason();
                    if (StrUtil.equals(Constant.STOP, finishReason)) {
                        var messageId = chatResponse.getMetadata().getId();
                        ToolResultHolder.put(messageId, Constant.REQUEST_ID, requestId);
                    }
                    String text = chatResponse.getResult().getOutput().getText();
                    outputBuilder.append(text);
                    return ChatEventVO.builder()
                            .eventData(text)
                            .eventType(ChatEventTypeEnum.DATA.getValue()) // eventType=1001 表示这是AI回复的文本片段
                            .build();
                })
                // concatWith：在大模型全部输出完毕后，追加一条结束标记
                // 为什么需要这个？
                // SSE流结束后服务端会断开连接，但前端无法区分是"正常结束"还是"网络异常断开"
                // 追加一条 eventType=1002 的STOP事件，前端收到就知道"AI回复完毕，可以放心显示发送按钮了"
                // 如果没有这条标记，前端只能靠连接断开+onerror事件判断，但正常结束和异常断开都会触发onerror
                .concatWith(Flux.defer(() -> {
                    // 通过请求id获取到参数列表，如果不为空，就将其追加到返回结果中
                    var map = ToolResultHolder.get(requestId);
                    if (CollUtil.isNotEmpty(map)) {
                        ToolResultHolder.remove(requestId); // 清除参数列表

                        // 响应给前端的参数数据
                        var chatEventVO = ChatEventVO.builder()
                                .eventData(map)
                                .eventType(ChatEventTypeEnum.PARAM.getValue())
                                .build();
                        return Flux.just(chatEventVO, STOP_EVENT);
                    }
                    return Flux.just(STOP_EVENT);
                }));
    }

    @Override
    public void stop(String sessionId) {
        // 从GENERATE_STATUS中移除该会话的标记
        // 移除后，chat()方法的takeWhile检测到false → Flux中断 → 大模型输出停止
        var hashOps = this.stringRedisTemplate.boundHashOps(GENERATE_STATUS_KEY);
        hashOps.delete(sessionId);
    }

    /**
     * 保存停止输出的记录
     *
     * @param conversationId 会话id
     * @param content        大模型输出的内容
     */
    private void saveStopHistoryRecord(String conversationId, String content) {
        this.chatMemory.add(conversationId, new AssistantMessage(content));
    }
}
