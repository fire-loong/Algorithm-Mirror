#include <iostream>
#include <vector>

int main() {
    int size;
    int target;
    if (!(std::cin >> size >> target) || size < 0 || size > 64) {
        return 2;
    }
    std::vector<int> values(size);
    for (int& value : values) {
        if (!(std::cin >> value)) {
            return 2;
        }
    }

    int left = 0;
    int right = size - 1;
#ifdef MIRROR_STRICT_BOUNDARY
    while (left < right) {
#else
    while (left <= right) {
#endif
        const int mid = left + (right - left) / 2;
        if (values[mid] == target) {
            std::cout << mid << '\n';
            return 0;
        }
        if (values[mid] < target) {
            left = mid + 1;
        } else {
            right = mid - 1;
        }
    }
    std::cout << -1 << '\n';
}
