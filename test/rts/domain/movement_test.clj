(ns rts.domain.movement-test
  (:require [clojure.test :refer [deftest is]]
            [rts.domain.movement :refer [step-unit-on-path]]))

(deftest unit-with-no-path-emits-no-events
  (let [unit {:id 1 :type :worker :position [0 0]}
        grid {:width 5 :height 5 :tiles {}}]
    (is (= [] (step-unit-on-path unit grid)))))

(deftest unit-with-passable-next-step-emits-unit-moved
  (let [unit {:id 1 :type :worker :position [0 0] :path [[1 0] [2 0]]}
        grid {:width 5 :height 5 :tiles {[0 0] :grass [1 0] :grass [2 0] :grass}}]
    (let [events (step-unit-on-path unit grid)]
      (is (= 1 (count events)))
      (is (= :unit-moved (-> events first :type)))
      (is (= 1 (-> events first :unit-id)))
      (is (= [1 0] (-> events first :position)))
      ;; path should be popped (rest of original)
      (is (= [[2 0]] (vec (-> events first :path)))))))

(deftest unit-with-impassable-next-step-recalculates-path
  (let [unit {:id 1 :type :worker :position [0 0] :path [[1 0] [2 0]]}
        ;; [1 0] is water (impassable), so path is blocked
        grid {:width 5 :height 5 :tiles {[0 0] :grass [1 0] :water [2 0] :grass}}]
    (let [events (step-unit-on-path unit grid)]
      (is (= 1 (count events)))
      (is (= :unit-destination-calculated (-> events first :type)))
      ;; should recalculate to [2 0]
      (is (some? (-> events first :path))))))

(deftest unit-reaching-goal-after-move-clears-path
  (let [unit {:id 1 :type :worker :position [0 0] :path [[1 0]]}
        grid {:width 5 :height 5 :tiles {[0 0] :grass [1 0] :grass}}]
    (let [events (step-unit-on-path unit grid)]
      (is (= 1 (count events)))
      (is (= :unit-moved (-> events first :type)))
      (is (= [1 0] (-> events first :position)))
      ;; path should be empty (or nil)
      (is (or (nil? (-> events first :path))
              (= [] (vec (-> events first :path))))))))
