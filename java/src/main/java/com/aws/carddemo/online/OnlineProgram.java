package com.aws.carddemo.online;

import com.aws.carddemo.cics.Task;

/** An online COBOL program. An instance is one run: its fields are the WORKING-STORAGE SECTION. */
public interface OnlineProgram {

    /** Runs the PROCEDURE DIVISION; always ends by throwing a {@link Task.Exit}. */
    void run(Task task);
}
