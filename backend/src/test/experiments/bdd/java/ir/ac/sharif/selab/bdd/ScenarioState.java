package ir.ac.sharif.selab.bdd;

import io.cucumber.spring.ScenarioScope;
import ir.ac.sharif.selab.domain.AppUser;
import ir.ac.sharif.selab.domain.Assignment;
import ir.ac.sharif.selab.domain.Course;
import ir.ac.sharif.selab.domain.Submission;
import ir.ac.sharif.selab.web.dto.CourseReportDto;
import ir.ac.sharif.selab.web.dto.SubmissionDto;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@ScenarioScope
public class ScenarioState {

    public AppUser instructor;
    public AppUser student;
    public AppUser otherStudent;
    public Course course;
    public Assignment assignment;
    public Submission submissionEntity;
    public SubmissionDto submission;
    public String pendingContent;
    public List<CourseReportDto> report;
    public Exception lastException;
}
