(ns rts.application.commands-test
  (:require [clojure.test :refer [deftest is]]
            [rts.application.commands :refer [decide handle]]
            [rts.domain.economy :refer [food-per-unit]]
            [rts.domain.time :refer [ticks-per-day ticks-per-season]]))

(defn- without-regrowth [events]
  (remove #(= :deposits-regrown (:type %)) events))

(deftest handle-applies-decided-events
  ;; a full forest does not regrow, so only the gathering shows up
  (is (= {:state {:grid {:width 6 :height 6 :tiles {[2 3] :forest}}
                  :units {1 {:type :forager :position [2 3]}}
                  :deposits {[2 3] {:food 49}}
                  :time {:tick 1}
                  :resources {:food 1}}
          :events [{:type :time-passed}
                   {:type :food-gathered :amount 1 :position [2 3]}]}
         (handle {:grid {:width 6 :height 6 :tiles {[2 3] :forest}}
                  :units {1 {:type :forager :position [2 3]}}
                  :deposits {[2 3] {:food 50}}}
                 {:cmd :tick}))))

(deftest handle-passes-errors-through
  (is (= {:error :unit-not-found}
         (handle {:units {}}
                 {:cmd :move-unit :unit-id 99}))))

(deftest decides-unit-destination-calculated-event
  (let [result (decide {:grid {:width 6 :height 6 :tiles {[2 3] :grass [3 4] :grass}}
                        :units {1 {:type :worker :position [2 3]}}}
                       {:cmd :move-unit :unit-id 1 :to [3 4]})]
    (is (= 1 (count result)))
    (is (= :unit-destination-calculated (-> result first :type)))
    (is (= 1 (-> result first :unit-id)))
    (is (= [[3 4]] (vec (-> result first :path))))))

(deftest move-unit-calculates-path
  (let [result (decide {:grid {:width 6 :height 6 :tiles {[2 3] :grass [3 3] :grass [4 4] :grass [3 4] :grass}}
                        :units {1 {:type :worker :position [2 3]}}}
                       {:cmd :move-unit :unit-id 1 :to [4 4]})]
    (is (= 1 (count result)))
    (is (= :unit-destination-calculated (-> result first :type)))
    (is (= 1 (-> result first :unit-id)))
    (let [path (vec (-> result first :path))]
      (is (<= 2 (count path)))  ;; at least 2 steps
      (is (= [4 4] (last path))))))

(deftest rejects-move-to-unreachable-destination
  (is (= {:error :unreachable}
         (decide {:grid {:width 6 :height 6 :tiles {[0 0] :grass [5 5] :grass
                                                    [1 0] :water [1 1] :water [1 2] :water [1 3] :water [1 4] :water [1 5] :water}}
                  :units {1 {:type :worker :position [0 0]}}}
                 {:cmd :move-unit :unit-id 1 :to [5 5]}))))

(deftest rejects-move-for-missing-unit
  (is (= {:error :unit-not-found}
         (decide {:units {}}
                 {:cmd :move-unit :unit-id 99 :to [4 5]}))))

(deftest rejects-unknown-command
  (is (= {:error :unknown-command}
         (decide {:units {}}
                 {:cmd :teleport :unit-id 1 :to [4 5]}))))

(deftest decides-unit-spawned-event
  (is (= [{:type :unit-spawned :unit-id 2 :unit-type :hunter :position [0 0]}]
         (decide {:grid {:width 6 :height 6}
                  :units {1 {:type :forager :position [2 3]}}}
                 {:cmd :spawn-unit :unit-id 2 :unit-type :hunter :at [0 0]}))))

(deftest rejects-spawn-for-taken-unit-id
  (is (= {:error :unit-id-taken}
         (decide {:grid {:width 6 :height 6}
                  :units {1 {:type :forager :position [2 3]}}}
                 {:cmd :spawn-unit :unit-id 1 :unit-type :hunter :at [0 0]}))))

(deftest decides-tick-gathers-for-each-forager-on-forest
  (is (= [{:type :time-passed}
          {:type :food-gathered :amount 1 :position [2 3]}]
         (without-regrowth
          (decide {:grid {:width 6 :height 6 :tiles {[2 3] :forest [0 0] :forest}}
                   :units {1 {:type :forager :position [2 3]}
                           2 {:type :hunter :position [0 0]}
                           3 {:type :forager :position [4 4]}}
                   :deposits {[2 3] {:food 1}}}
                  {:cmd :tick})))))

(deftest tick-gather-is-limited-to-the-tile-stock
  (let [world (fn [stock] {:grid {:width 6 :height 6 :tiles {[2 3] :forest}}
                           :units {1 {:type :forager :position [2 3]}}
                           :deposits {[2 3] {:food stock}}
                           :time {:tick (+ ticks-per-season (quot ticks-per-season 2))}})]
		;; mid-summer a forager would gather 2, but the tile holds only 1
    (is (= [{:type :time-passed}
            {:type :food-gathered :amount 1 :position [2 3]}]
           (without-regrowth (decide (world 1) {:cmd :tick}))))
		;; an exhausted tile gives nothing, and "gathered 0" is not recorded
    (is (= [{:type :time-passed}]
           (without-regrowth (decide (world 0) {:cmd :tick}))))))

(deftest tick-foragers-sharing-a-tile-cannot-take-more-than-it-holds
  (let [state {:grid {:width 6 :height 6 :tiles {[2 3] :forest}}
               :units {1 {:id 1 :type :forager :position [2 3]}
                       2 {:id 2 :type :forager :position [2 3]}}
               :deposits {[2 3] {:food 1}}
               :time {:tick (+ ticks-per-season (quot ticks-per-season 2))}}
        gathered (->> (decide state {:cmd :tick})
                      (filter #(= :food-gathered (:type %)))
                      (map :amount)
                      (reduce + 0))]
    (is (= 1 gathered))))

(deftest decides-tick-with-no-foragers
  (is (= [{:type :time-passed}]
         (decide {:grid {:width 6 :height 6}
                  :units {2 {:type :hunter :position [0 0]}}}
                 {:cmd :tick}))))

(deftest tick-yield-varies-with-season
  (let [world (fn [tick] {:grid {:width 6 :height 6 :tiles {[2 3] :forest}}
                          :units {1 {:type :forager :position [2 3]}}
                          :deposits {[2 3] {:food 5}}
                          :time {:tick tick}})
        mid-summer (+ ticks-per-season (quot ticks-per-season 2))
        mid-winter (+ (* 3 ticks-per-season) (quot ticks-per-season 2))]
    (is (= [{:type :time-passed}
            {:type :food-gathered :amount 2 :position [2 3] }]
           (without-regrowth (decide (world mid-summer) {:cmd :tick}))))
		;; nothing grows in winter — and "gathered 0 food" is not a fact worth recording
    (is (= [{:type :time-passed}]
           (without-regrowth (decide (world mid-winter) {:cmd :tick}))))))

(deftest tick-consumes-food-when-a-day-completes
  (let [world (fn [tick] {:grid {:width 6 :height 6}
                          :units {1 {:type :forager :position [0 0]}
                                  2 {:type :hunter :position [1 1]}}
                          :deposits {[0 0] {:food 1}}
                          :time {:tick tick}})
        last-tick-of-day (dec ticks-per-day)]
		;; this tick completes the day: everyone eats
    (is (= [{:type :time-passed}
            {:type :food-consumed :amount (* food-per-unit 2)}]
           (decide (world last-tick-of-day) {:cmd :tick})))
		;; mid-day tick: no meal
    (is (= [{:type :time-passed}]
           (decide (world (inc last-tick-of-day)) {:cmd :tick})))))

(deftest rejects-move-outside-grid
  (is (= {:error :out-of-bounds}
         (decide {:grid {:width 3 :height 2}
                  :units {1 {:type :worker :position [2 1]}}}
                 {:cmd :move-unit :unit-id 1 :to [3 1]}))))

(deftest tick-moves-units-on-paths-and-forages-stationary-units
  (let [state {:grid {:width 6 :height 6 :tiles {[0 0] :grass [1 0] :grass [2 3] :forest}}
               :units {1 {:id 1 :type :worker :position [0 0] :path [[1 0]]}
                       2 {:id 2 :type :forager :position [2 3]}}
               :deposits {[2 3] {:food 10}}
               :time {:tick 0}}
        events (decide state {:cmd :tick})]
		;; should emit: time-passed, unit-moved (unit 1), food-gathered (unit 2 on forest)
    (is (some #(= :time-passed (:type %)) events))
    (is (some #(and (= :unit-moved (:type %)) (= 1 (:unit-id %))) events))
    (is (some #(= :food-gathered (:type %)) events))
		;; unit 2 is stationary and on forest, so it forages
    (is (not (some #(and (= :unit-moved (:type %)) (= 2 (:unit-id %))) events)))))

(deftest tick-regrows-a-partly-filled-forest
  (let [state {:grid {:width 2 :height 1 :tiles {[1 0] :forest}}
               :units {}
               :deposits {[1 0] {:food 10}}
               :time {:tick 0}}]
    (is (= [:time-passed :deposits-regrown]
           (map :type (decide state {:cmd :tick}))))
    (is (pos? (get-in (second (decide state {:cmd :tick})) [:changes [1 0] :food])))
    (is (< 10 (get-in (:state (handle state {:cmd :tick})) [:deposits [1 0] :food])))))
