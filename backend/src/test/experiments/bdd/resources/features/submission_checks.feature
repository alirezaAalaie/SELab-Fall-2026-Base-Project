Feature: Submission checks and course reporting

  Background:
    Given a published course with an enrolled student and a published assignment

  Scenario: Student submits specific text content
    When the student submits the text answer "پاسخ من"
    Then the student's latest submission has text "پاسخ من"
    And the instructor sees the submission in the review list

  Scenario: Instructor grades a submitted answer
    Given the student has submitted a text answer
    When the instructor grades the submission with 15 and feedback "خوب"
    Then the student sees grade 15 and feedback "خوب"
    And the grade letter is "ج"

  Scenario: Course report reflects submitted assignments
    Given another enrolled student has submitted an answer for the assignment
    When the instructor views the course report
    Then the course report shows 1 submission for the assignment
    And the assignment submission rate is 50.0 percent
