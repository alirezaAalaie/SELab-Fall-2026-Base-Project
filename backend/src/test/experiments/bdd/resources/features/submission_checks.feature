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

  Scenario: Student updates an ungraded submission
    Given the student has submitted the text answer "پاسخ اولیه"
    When the student submits the text answer "پاسخ ویرایش‌شده"
    Then the student's latest submission has text "پاسخ ویرایش‌شده"

  Scenario: Student cannot update a graded submission
    Given the student has submitted the text answer "پاسخ اولیه"
    And the instructor has graded the submission with 17 and feedback "خوب"
    When the student attempts to submit the text answer "پاسخ جدید"
    Then the submission is rejected with message "پاسخ نمره‌دار قابل ویرایش نیست"
    And the student's latest submission has text "پاسخ اولیه"

  Scenario Outline: Instructor cannot assign an out-of-range grade
    Given the student has submitted a text answer
    When the instructor attempts to grade the submission with <grade> and feedback "نامعتبر"
    Then the grading is rejected with message "نمره باید بین ۰ تا ۲۰ باشد"

    Examples:
      | grade |
      | -1    |
      | 21    |
