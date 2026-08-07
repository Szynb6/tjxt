package com.tianji.aigc.knowledge;

import com.tianji.api.client.course.CourseClient;
import com.tianji.api.dto.course.CourseBaseInfoDTO;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * 启动时将课程数据导入Milvus知识库
 */
@Slf4j
@Component
public class CourseKnowledgeLoader implements CommandLineRunner {

    @Resource
    private VectorStore vectorStore;

    @Resource
    private CourseClient courseClient;

    private static final List<Long> COURSE_IDS = List.of(
            1880521847886917634L,
            1880522777017528321L,
            1880524734406930434L,
            1880528608253521922L,
            1880529742615621634L,
            1880529463279169537L,
            1880531521654829057L,
            1880532172006830082L,
            1880532674207625218L,
            1880533253575225346L
    );

    @Override
    public void run(String... args) {
        log.info("开始加载知识库，共{}门课程", COURSE_IDS.size());

        List<Document> docs = COURSE_IDS.stream()
                .map(id -> {
                    try {
                        CourseBaseInfoDTO course = courseClient.baseInfo(id, true);
                        return new Document(
                                buildCourseText(course),
                                Map.of("courseId", id)
                        );
                    } catch (Exception e) {
                        log.warn("加载课程{}失败: {}", id, e.getMessage());
                        return null;
                    }
                })
                .filter(doc -> doc != null)
                .toList();

        if (!docs.isEmpty()) {
            vectorStore.add(docs);
            log.info("知识库加载完成，成功导入{}门课程", docs.size());
        }
    }

    private String buildCourseText(CourseBaseInfoDTO course) {
        return String.format(
                "课程名称：%s\n" +
                "课程分类：%s\n" +
                "适用人群：%s\n" +
                "课程介绍：%s\n" +
                "课程详情：%s",
                course.getName(),
                course.getCateNames() != null ? course.getCateNames() : "未分类",
                course.getUsePeople() != null ? course.getUsePeople() : "不限",
                course.getIntroduce() != null ? course.getIntroduce() : "无",
                course.getDetail() != null ? course.getDetail() : "无"
        );
    }
}
