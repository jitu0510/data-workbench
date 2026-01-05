package com.tyss.data.workbench.be.service.impl;

import com.tyss.data.workbench.be.data.model.dto.ApiResponse;
import com.tyss.data.workbench.be.service.HomeService;
import com.tyss.data.workbench.be.utils.Constants;
import com.tyss.data.workbench.be.utils.ResponseUtil;
import lombok.RequiredArgsConstructor;
import org.bson.Document;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationResults;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
@RequiredArgsConstructor
public class HomeServiceImpl implements HomeService {

    private final MongoTemplate mongoTemplate;

    public static List<String> getDatesBetween(LocalDate startDate, LocalDate endDate) {
        List<String> dates = new ArrayList<>();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        while (!endDate.isAfter(startDate)) {
            dates.add(endDate.format(formatter));
            endDate = endDate.plusDays(1);
        }
        return dates;
    }

    public static List<String> getMonthsBetween(LocalDate startDate, LocalDate endDate) {
        List<String> months = new ArrayList<>();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM");
        LocalDate currentMonth = endDate.withDayOfMonth(1);

        while (!currentMonth.isAfter(startDate.withDayOfMonth(1))) {
            months.add(currentMonth.format(formatter));
            currentMonth = currentMonth.plusMonths(1);
        }

        return months;
    }

    @Override
    public ResponseEntity<ApiResponse> getStatistics(LocalDate startDate, LocalDate endDate, String projectId) {
        Map<String, List<Map<String, Object>>> dataCountMap = new HashMap<>();

        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z");
        ZoneId zoneId = ZoneId.of(Constants.ZONE_ID);
        String startDateString = ZonedDateTime.of(startDate.atTime(23, 59, 59), zoneId).format(formatter);
        String endDateString = ZonedDateTime.of(endDate.atStartOfDay(), zoneId).format(formatter);
        long daysBetween = ChronoUnit.DAYS.between(endDate, startDate);
        List<String> dates = daysBetween <= 31 ? getDatesBetween(startDate, endDate) : getMonthsBetween(startDate, endDate);
        String dateFormat = daysBetween <= 31 ? "%Y-%m-%d" : "%Y-%m";

        Map<String, Integer> comparatorCount = getTestCaseCount(startDateString, endDateString, Constants.COMPARATOR, dateFormat, projectId);
        Map<String, Integer> qualityCount = getTestCaseCount(startDateString, endDateString, Constants.QUALITY, dateFormat, projectId);
        Map<String, Integer> connectionCount = getDataConnectionCount(startDateString, endDateString, dateFormat, projectId);

        dataCountMap.put("dataConnection", getDataCount(connectionCount, dates));
        dataCountMap.put(Constants.COMPARATOR, getDataCount(comparatorCount, dates));
        dataCountMap.put(Constants.QUALITY, getDataCount(qualityCount, dates));

        return ResponseUtil.getOkResponse(dataCountMap);
    }

    private List<Map<String, Object>> getDataCount(Map<String, Integer> data, List<String> dates){
        return dates.stream()
                .map(date -> {
                    Map<String, Object> dataMap = new HashMap<>();
                    dataMap.put(Constants.DATE, date);
                    dataMap.put(Constants.COUNT, data.getOrDefault(date, 0)); // Set count to 0 if date is missing
                    return dataMap;
                })
                .toList();
    }

    private Map<String, Integer> getTestCaseCount(String startDateString, String endDateString, String testCaseType, String dateFormat, String projectId) {
        Aggregation testCaseAggregation = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("projectId").is(projectId).
                        andOperator(Criteria.where("type").is(testCaseType)
                                .and("createdOn").gte(endDateString).lte(startDateString))),
                Aggregation.addFields().addField("createdDate")
                        .withValue(new Document("$dateFromString",
                                new Document("dateString", "$createdOn")
                                        .append("format", "%Y-%m-%d %H:%M:%S %z")
                        )).build(),
                Aggregation.project()
                        .andExpression("{$dateToString: {format: '" + dateFormat + "', date: '$createdDate'}}")
                        .as(Constants.FORMATTED_DATE),
                Aggregation.group(Constants.FORMATTED_DATE)
                        .count().as(Constants.COUNT),
                Aggregation.project(Constants.COUNT)
                        .and(Constants.ID).as(Constants.DATE)
        );

        AggregationResults<Document> results = mongoTemplate.aggregate(testCaseAggregation, "testcases", Document.class);
        Map<String, Integer> testCaseCount = new TreeMap<>();
        for (Document doc : results) {
            String date = doc.getString(Constants.DATE);
            Integer count = doc.getInteger(Constants.COUNT);
            testCaseCount.put(date, count);
        }
        return testCaseCount;
    }

    private Map<String, Integer> getDataConnectionCount(String startDateString, String endDateString, String dateFormat, String projectId) {
        Aggregation connectionAggregation = Aggregation.newAggregation(
                Aggregation.match(
                        Criteria.where(Constants.ID).is(projectId).andOperator(Criteria.where("dataConnections")
                                .elemMatch(Criteria.where("createdOn").gte(endDateString)
                                        .lte(startDateString)))),
                Aggregation.unwind("dataConnections"),
                Aggregation.addFields().addField("createdDate")
                        .withValue(
                                new Document("$dateFromString",
                                        new Document("dateString", "$dataConnections.createdOn")
                                                .append("format", "%Y-%m-%d %H:%M:%S %z")
                                )
                        ).build(),
                Aggregation.project()
                        .andExpression("{$dateToString: {format: '" + dateFormat + "', date: '$createdDate'}}")
                        .as(Constants.FORMATTED_DATE),
                Aggregation.group(Constants.FORMATTED_DATE)
                        .count().as(Constants.COUNT),
                Aggregation.project(Constants.COUNT)
                        .and(Constants.ID).as(Constants.DATE)
        );

        AggregationResults<Document> connectionResult = mongoTemplate.aggregate(connectionAggregation, "projects", Document.class);
        Map<String, Integer> connectionCount = new TreeMap<>();
        for (Document doc : connectionResult) {
            String date = doc.getString(Constants.DATE);
            Integer count = doc.getInteger(Constants.COUNT);
            connectionCount.put(date, count);
        }
        return connectionCount;
    }

    @Override
    public ResponseEntity<ApiResponse> getRecentActivities(String projectId) {
        Aggregation aggregation = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("projectId").is(projectId)),
                Aggregation.sort(Sort.by(Sort.Order.desc("lastUpdateOn"))),
                Aggregation.limit(20)
        );

        AggregationResults<Document> results = mongoTemplate.aggregate(aggregation, "testcases", Document.class);
        List<Document> documents = results.getMappedResults();

        List<Map<String, Object>> name = documents.stream()
                .map(this::mapDocumentToTestcase)
                .toList();

        return ResponseUtil.getOkResponse(name);

    }

    private Map<String, Object> mapDocumentToTestcase(Document document) {
        DateTimeFormatter dateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss 'IST'");
        String name = document.getString("name");
        String modifiedBy = document.getString("modifiedByName");
        String lastUpdateOn = document.getString("lastUpdateOn");

        LocalDateTime updateDateTime = LocalDateTime.parse(lastUpdateOn, dateTimeFormatter);
        LocalDateTime now = LocalDateTime.now();
        long days = ChronoUnit.DAYS.between(updateDateTime, now);
        long hoursAgo = ChronoUnit.HOURS.between(updateDateTime, now) % 24;
        long minutesAgo = ChronoUnit.MINUTES.between(updateDateTime, now) % 60;
        String timeAgo = (days > 0) ? days + " day(s) ago" :
                (hoursAgo > 0) ? hoursAgo + " hour(s) ago" :
                        minutesAgo + " minute(s) ago";

        Map<String, Object> map = new TreeMap<>();
        map.put("testCaseName", name);
        map.put("modifiedBy", modifiedBy);
        map.put("timeAgo", timeAgo);
        return map;
    }

}
