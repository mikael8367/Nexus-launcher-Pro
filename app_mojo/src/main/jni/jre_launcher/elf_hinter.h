//
// Created by maks on 20.09.2025.
//

#ifndef POJAVLAUNCHER_ELF_HINTER_H
#define POJAVLAUNCHER_ELF_HINTER_H

#define HINTER_STACK_SIZE 512

typedef struct {
    void* popstack[HINTER_STACK_SIZE];
    int stack_top;
} hinter_t;

void hinter_process(hinter_t* hinter, const char* lib);
void hinter_free(hinter_t* hinter);

#endif //POJAVLAUNCHER_ELF_HINTER_H
