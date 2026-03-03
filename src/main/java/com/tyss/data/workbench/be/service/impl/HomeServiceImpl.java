package com.tyss.data.workbench.be.service.impl;

import com.tyss.data.workbench.be.data.model.dto.ApiResponse;
import com.tyss.data.workbench.be.data.model.entities.Result;
import com.tyss.data.workbench.be.data.model.entities.TestCase;
import com.tyss.data.workbench.be.repository.ResultRepository;
import com.tyss.data.workbench.be.repository.TestCaseRepository;
import com.tyss.data.workbench.be.service.HomeService;
import com.tyss.data.workbench.be.utils.Constants;
import com.tyss.data.workbench.be.utils.ResponseUtil;
import lombok.RequiredArgsConstructor;
import org.bson.Document;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.*;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class HomeServiceImpl implements HomeService {

    private final MongoTemplate mongoTemplate;

    @Autowired
    private ResultRepository resultRepository;

    @Autowired
    private TestCaseRepository testCaseRepository;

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

    public ResponseEntity<ApiResponse> getExecutionStatistics(LocalDate startDate, LocalDate endDate, String projectId) {

        boolean isDaily = ChronoUnit.DAYS.between(startDate, endDate) <= 31;
        List<String> dates = isDaily ? getDatesBetween(startDate, endDate)
                : getMonthsBetween(startDate, endDate);

        // FETCH RESULTS
        List<Result> results = resultRepository.
                findAllByProjectIdAndCreatedOnBetween(projectId,
                        startDate.atStartOfDay(),
                        endDate.atTime(23, 59, 59));

        // FETCH TESTCASES (Only once!)
        List<TestCase> testcases = testCaseRepository.findByProjectId(projectId);

        Map<String, String> testCaseTypeMap = testcases.stream()
                .collect(Collectors.toMap(TestCase::getId, TestCase::getType));

        // GENERATE COUNTS
        Map<String, Integer> comparatorCount = getCount(results, testCaseTypeMap, Constants.COMPARATOR, dates, isDaily);
        Map<String, Integer> qualityCount    = getCount(results, testCaseTypeMap, Constants.QUALITY, dates, isDaily);

        // status map same logic
        Map<String, Map<String, Long>> statusMap = getStatus(results, dates, isDaily);

        Map<String, Object> response = new HashMap<>();

        response.put("comparator", buildFinalStats(comparatorCount, statusMap, dates));
        response.put("quality", buildFinalStats(qualityCount, statusMap, dates));

        return ResponseUtil.getOkResponse(response);
    }

    private List<Map<String, Object>> buildFinalStats(
            Map<String, Integer> countMap,
            Map<String, Map<String, Long>> statusMap,
            List<String> dates) {

        List<Map<String, Object>> list = new ArrayList<>();

        for (String date : dates) {
            Map<String, Object> row = new HashMap<>();

            // date
            row.put("date", date);

            // count (default 0)
            row.put("count", countMap.getOrDefault(date, 0));

            // status object
            Map<String, Long> status = statusMap.getOrDefault(date, new HashMap<>());

            Map<String, Long> statusObj = new HashMap<>();
            statusObj.put(Constants.PASSED, status.getOrDefault(Constants.PASSED, 0L));
            statusObj.put(Constants.FAILED, status.getOrDefault(Constants.FAILED, 0L));

            row.put("status", statusObj);

            list.add(row);
        }

        return list;
    }

    private Map<String, Map<String, Long>> getStatus(
            List<Result> results,
            List<String> allDates,
            boolean isDaily) {

        Map<String, Map<String, Long>> statusMap = new HashMap<>();

        // Initialize all dates with 0 pass, 0 fail
        for (String d : allDates) {
            Map<String, Long> status = new HashMap<>();
            status.put(Constants.PASSED, 0L);
            status.put(Constants.FAILED, 0L);
            statusMap.put(d, status);
        }

        DateTimeFormatter dailyFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        DateTimeFormatter monthlyFmt = DateTimeFormatter.ofPattern("yyyy-MM");

        for (Result r : results) {

            // Decide date key based on isDaily
            String dateKey;
            if (isDaily) {
                dateKey = r.getCreatedOn().format(String.valueOf(dailyFmt));
            } else {
                dateKey = r.getCreatedOn().format(String.valueOf(monthlyFmt));
            }

            // Skip if date outside range
            if (!statusMap.containsKey(dateKey)) continue;

            // Get pass/fail bucket
            Map<String, Long> bucket = statusMap.get(dateKey);

            if (Constants.PASSED.equalsIgnoreCase(r.getStatus())) {
                bucket.put(Constants.PASSED, bucket.get(Constants.PASSED) + 1);
            } else if (Constants.FAILED.equalsIgnoreCase(r.getStatus())) {
                bucket.put(Constants.FAILED, bucket.get(Constants.FAILED) + 1);
            }
        }

        return statusMap;
    }

    private Map<String, Map<String, Long>> getStatusByDate(
            String projectId,
            LocalDate startDate,
            LocalDate endDate,
            String dateFormat) {

        MatchOperation match = Aggregation.match(
                Criteria.where("projectId").is(projectId)
                        .and("createdOn").gte(startDate.atStartOfDay())
                        .lte(endDate.atTime(23, 59, 59))
        );

        ProjectionOperation project = Aggregation.project()
                .andExpression("status").as("status")
                .andExpression("dateToString({'format': '" + dateFormat + "', 'date': '$createdOn'})")
                .as("grp");

        GroupOperation group = Aggregation.group("grp")
                .sum(ConditionalOperators.when(Criteria.where("status").is(Constants.PASSED)).then(1).otherwise(0))
                .as("pass")
                .sum(ConditionalOperators.when(Criteria.where("status").is(Constants.FAILED)).then(1).otherwise(0))
                .as("fail");

        Aggregation agg = Aggregation.newAggregation(match, project, group, Aggregation.sort(Sort.by("_id")));

        List<Document> results = mongoTemplate.aggregate(agg, "result", Document.class).getMappedResults();

        Map<String, Map<String, Long>> map = new HashMap<>();

        for (Document d : results) {
            Map<String, Long> status = new HashMap<>();
            status.put("pass", d.getLong("pass"));
            status.put("fail", d.getLong("fail"));
            map.put(d.getString("_id"), status);
        }

        return map;
    }

    private Map<String, Integer> getCount(
            List<Result> results,
            Map<String, String> testCaseTypeMap,
            String type,
            List<String> allDates,
            boolean isDaily) {

        Map<String, Integer> countMap = new HashMap<>();

        for (String d : allDates) {
            countMap.put(d, 0);
        }

        DateTimeFormatter dailyFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        DateTimeFormatter monthlyFmt = DateTimeFormatter.ofPattern("yyyy-MM");

        for (Result r : results) {

            // Determine testcase type using testCaseId
            String testType = testCaseTypeMap.get(r.getTestCaseId());

            // If type filter provided, skip non-matching testcases
            if (type != null && !type.equals(testType)) {
                continue;
            }

            // Extract date
            String dateKey;

            if (isDaily) {
                dateKey = r.getCreatedOn().format(String.valueOf(dailyFmt));
            } else {
                dateKey = r.getCreatedOn().format(String.valueOf(monthlyFmt));
            }

            // Increment count
            countMap.put(dateKey, countMap.getOrDefault(dateKey, 0) + 1);
        }

        return countMap;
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
                Aggregation.sort(Sort.by(Sort.Order.desc("lastUpdatedOn"))),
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
        String lastUpdatedOn = document.getString("lastUpdatedOn");

        LocalDateTime updateDateTime = LocalDateTime.parse(lastUpdatedOn, dateTimeFormatter);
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

    @Override
    public ResponseEntity<ApiResponse> getExecutionSummary(
            LocalDate startDate,
            LocalDate endDate,
            String projectId
    ) {
        Map<String, Object> summary =
                getExecutionStatisticsByType(startDate, endDate, projectId);

        return ResponseUtil.getOkResponse(summary);
    }

    public Map<String, Object> getExecutionStatisticsByType(
            LocalDate startDate,
            LocalDate endDate,
            String projectId) {

        // Normalize date range if reversed
        if (startDate.isBefore(endDate)) {
            LocalDate tmp = startDate;
            startDate = endDate;
            endDate = tmp;
        }

        List<Result> allResults = resultRepository.findByProjectId(projectId);

        // Convert & filter by date
        List<Result> filtered = new ArrayList<>();

        for (Result r : allResults) {

            if (r.getCreatedOn() == null || r.getType() == null)
                continue;

            // Convert IST date → ISO offset date
            String fixedDate = r.getCreatedOn()
                    .replace(" IST", " +05:30")
                    .replace(" ", "T")
                    .replace("T+", "+");

            OffsetDateTime odt;

            try {
                odt = OffsetDateTime.parse(fixedDate); // ISO parse
            } catch (Exception e) {
                System.out.println("Failed parse: " + fixedDate);
                continue;
            }

            LocalDate createdDate = odt.toLocalDate();

            // Check date range
            if (!createdDate.isBefore(endDate) && !createdDate.isAfter(startDate)) {
                filtered.add(r);
            }
        }

        // Group by type → comparator, quality, others
        Map<String, Object> finalResponse = new HashMap<>();

        // Separate types you need
        finalResponse.put("comparator",
                buildTypeSummary(filtered, "comparator"));

        finalResponse.put("quality",
                buildTypeSummary(filtered, "quality"));

        return finalResponse;
    }

    private Map<String, Object> buildTypeSummary(List<Result> results, String type) {

        System.out.println(results.size());
        // Filter by type (ignore case)
        List<Result> typeResults = results.stream()
                .filter(r -> type.equalsIgnoreCase(r.getType()))
                .toList();

        Map<String, Long> statusMap = new HashMap<>();

        for (Result r : typeResults) {
            String status = r.getStatus();
            if (status == null) continue;

            System.out.println(status);
            status = status.trim();
            statusMap.put(status, statusMap.getOrDefault(status, 0L) + 1);
        }
        System.out.println("StatusMap: "+statusMap);

        Map<String, Object> summary = new HashMap<>();
        summary.put("count", typeResults.size());
        summary.put("status", statusMap);

        return summary;
    }

}
