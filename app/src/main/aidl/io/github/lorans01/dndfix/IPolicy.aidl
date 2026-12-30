package io.github.lorans01.dndfix;
import android.os.Bundle;
interface IPolicy {
    Bundle inspect(int action) = 1;
    void destroy() = 16777114;
}
