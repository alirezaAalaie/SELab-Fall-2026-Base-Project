Feature: Assignment submission and review

  Background:
    Given a published course with an enrolled student and a published assignment

  Scenario: Student submits a text answer
    When the student submits a text answer
    Then the submission is stored for the assignment
    And the instructor sees the submission in the review list

  Scenario: Student submits a link answer
    When the student submits a link answer
    Then the submission is stored for the assignment
    And the instructor sees the submission in the review list

  Scenario Outline: Instructor reviews a submission and the student sees the result
    Given the student has submitted a text answer
    When the instructor grades the submission with <grade> and feedback "<feedback>"
    Then the student sees grade <grade> and feedback "<feedback>"
    And the grade letter is "<letter>"

    Examples:
      | grade | feedback             | letter |
      | 18    | عالی بود             | الف    |
      | 16    | پاسخ قابل قبول است   | ب      |
      | 14    | خوب ولی قابل بهبود   | ج      |
      | 12    | متوسط                | د      |
      | 10    | حداقل نمره قبولی     | ه      |
      | 9     | نیاز به بازنویسی دارد | و      |
