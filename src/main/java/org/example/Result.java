package org.example;

import lombok.Getter;
import lombok.Setter;

import java.util.HashMap;
import java.util.Map;

@Getter
@Setter
public class Result {
    @Setter
    @Getter
    public static class ABC{
        // количество инструкций изменения локальных переменных: ISTORE, LSTORE, FSTORE, DSTORE, ASTORE, IINC
        int assignments = 0;
        // количество инструкций вызова: INVOKEVIRTUAL, INVOKESTATIC, INVOKESPECIAL, INVOKEINTERFACE, INVOKEDYNAMIC
        int branches = 0;
        // количество инструкций условного перехода (IF*, IFNULL, IFNONNULL), а также TABLESWITCH и LOOKUPSWITCH
        int conditions= 0;
        // ABC = sqrt(A² + B² + C²)
        // Необходимо вычислить компоненты ABC и итоговое значение для каждого класса и для проекта целиком.
        float abc = 0;

        public void update(int a, int b, int c) {
            assignments += a;
            branches += b;
            conditions += c;
        }
    }

    private Map<String, ABC> abcPerClass = new HashMap<>();



    int maxDepthInheritors = 0;
    int totalInheritors = 0;
    int avgDepthInheritors = 0;
    // Для обеих метрик учитывается наследование внутри анализируемого JAR.
    // Если родительский класс отсутствует в JAR, его наследник считается корневым (глубина 0).

    // количество инструкций изменения локальных переменных: ISTORE, LSTORE, FSTORE, DSTORE, ASTORE, IINC
    int assignments = 0;
    // количество инструкций вызова: INVOKEVIRTUAL, INVOKESTATIC, INVOKESPECIAL, INVOKEINTERFACE, INVOKEDYNAMIC
    int branches = 0;
    // количество инструкций условного перехода (IF*, IFNULL, IFNONNULL), а также TABLESWITCH и LOOKUPSWITCH
    int conditions = 0;
    // ABC = sqrt(A² + B² + C²)
    // Необходимо вычислить компоненты ABC и итоговое значение для каждого класса и для проекта целиком.
    float abc;

    int overridedCounter = 0;
    int avgOverrided = 0;

    int fieldCounter = 0;
    int classCounter = 0;
    int avgFields;


}
