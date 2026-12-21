package de.schulbuddy;

import java.util.List;

final class QuestionExtractionCallbacks {
    interface Status {
        void onResult(QuestionModelStatus status, Exception error);
    }

    interface Download {
        void onComplete(Exception error);
    }

    interface Result {
        void onComplete(List<Note.Question> questions, Exception error);
    }

    interface Caption {
        void onComplete(String caption, Exception error);
    }

    private QuestionExtractionCallbacks() {
    }
}
