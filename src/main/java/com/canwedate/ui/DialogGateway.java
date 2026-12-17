package com.canwedate.ui;

import java.util.List;

public interface DialogGateway {
    String askQuestion(String questionKey, List<String> optionKeys);
    void showVerdict(String verdictKey);
}
