package ir.ac.sharif.selab.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;

@Component
public class GradeScale {

    private static final GradingPolicy DEFAULT_POLICY = new ThresholdGradingPolicy(
            0,
            20,
            "نامعتبر",
            List.of(
                    new ThresholdBand(18, "الف"),
                    new ThresholdBand(16, "ب"),
                    new ThresholdBand(14, "ج"),
                    new ThresholdBand(12, "د"),
                    new ThresholdBand(10, "ه"),
                    new ThresholdBand(0, "و")));

    private final GradingPolicy policy;

    @Autowired
    public GradeScale() {
        this(DEFAULT_POLICY);
    }

    GradeScale(GradingPolicy policy) {
        this.policy = Objects.requireNonNull(policy, "policy");
    }

    public String letterFor(Integer grade) {
        if (grade == null) {
            return null;
        }
        return policy.letterFor(grade);
    }

    /**
     * Strategy for mapping an integer numeric grade to a letter label.
     */
    interface GradingPolicy {
        String letterFor(int grade);
    }

    /**
     * Inclusive lower-bound threshold paired with its letter grade label.
     */
    record ThresholdBand(int minInclusive, String letter) {
    }

    private static final class ThresholdGradingPolicy implements GradingPolicy {

        private final int minGrade;
        private final int maxGrade;
        private final String invalidLabel;
        private final List<ThresholdBand> descendingBands;

        private ThresholdGradingPolicy(int minGrade,
                                       int maxGrade,
                                       String invalidLabel,
                                       List<ThresholdBand> descendingBands) {
            this.minGrade = minGrade;
            this.maxGrade = maxGrade;
            this.invalidLabel = invalidLabel;
            this.descendingBands = descendingBands;
        }

        @Override
        public String letterFor(int grade) {
            if (grade < minGrade || grade > maxGrade) {
                return invalidLabel;
            }
            for (ThresholdBand band : descendingBands) {
                if (grade >= band.minInclusive()) {
                    return band.letter();
                }
            }
            return invalidLabel;
        }
    }
}
